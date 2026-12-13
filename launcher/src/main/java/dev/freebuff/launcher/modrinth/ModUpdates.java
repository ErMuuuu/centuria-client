package dev.freebuff.launcher.modrinth;

import com.google.gson.*;
import dev.freebuff.launcher.modpack.*;
import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.function.LongConsumer;
import static dev.freebuff.launcher.modrinth.PackMods.Failure;
import static dev.freebuff.launcher.modrinth.ModrinthModels.*;

/** Hash-identified, reviewed updates. All downloads finish before either mod directory changes. */
public final class ModUpdates {
    public record Change(String project,String title,String from,String to,boolean enabled,List<String> oldKeys,ModrinthFile file){
        public Change{oldKeys=List.copyOf(oldKeys);}
    }
    public record Plan(String id,String name,String minecraft,String loader,Map<String,String> original,List<Change> changes,int unknown){
        public Plan{original=Map.copyOf(original);changes=List.copyOf(changes);}
        public long bytes(){return changes.stream().mapToLong(c->Math.max(0,c.file().size())).sum();}
    }
    private record Found(PackMods.Entry entry,String project,ModrinthVersion version){}
    private record Choice(String project,ModrinthVersion version,boolean enabled){}
    private final ModpackManager manager;
    private final ModrinthService api;
    private final PackMods mods;
    public ModUpdates(ModpackManager manager,ModrinthService api){this.manager=manager;this.api=api;this.mods=new PackMods(manager);}
    private static void interrupted()throws InterruptedException{if(Thread.currentThread().isInterrupted())throw new InterruptedException();}
    private static boolean compatible(ModrinthVersion version,Modpack pack){return version.gameVersions().contains(pack.mcVersion)&&version.loaders().contains(pack.loader);}
    private static boolean newer(ModrinthVersion candidate,ModrinthVersion current){
        if(candidate.id().equals(current.id()))return false;
        try{return Instant.parse(candidate.datePublished()).isAfter(Instant.parse(current.datePublished()));}catch(RuntimeException invalid){return false;}
    }
    private ModrinthVersion latest(String project,Modpack pack,Map<String,List<ModrinthVersion>> versions)throws IOException,InterruptedException{
        List<ModrinthVersion> found=versions.get(project);
        if(found==null){found=api.versions(project,pack.mcVersion,pack.loader);versions.put(project,found);}
        return found.stream().filter(v->compatible(v,pack)&&v.versionType().equals("release"))
            .max(Comparator.comparing(v->{try{return Instant.parse(v.datePublished());}catch(RuntimeException invalid){return Instant.MIN;}}))
            .orElseThrow(()->new Failure("modops.noCompatible"));
    }
    /** null means all installed files, including disabled mods. No disk writes or downloads here. */
    public Plan plan(Modpack pack,Set<String> selected)throws IOException,InterruptedException{
        if(pack.busy||pack.sessionStart>0)throw new Failure("ux.closeGame");
        if(pack.operation.get())throw new Failure("ux.working");
        List<PackMods.Entry> entries=mods.list(pack);Map<String,String> original=mods.fingerprint(pack);
        var lookup=new JsonObject();List<String> hashes=original.values().stream().distinct().toList();
        for(int i=0;i<hashes.size();i+=500){interrupted();JsonObject part=api.versionFiles(hashes.subList(i,Math.min(i+500,hashes.size())));part.entrySet().forEach(e->lookup.add(e.getKey(),e.getValue()));}
        Map<String,Found> byKey=new LinkedHashMap<>();Map<String,List<Found>> projects=new LinkedHashMap<>();
        for(var entry:entries){
            String hash=original.get(entry.key());if(!lookup.has(hash)||!lookup.get(hash).isJsonObject())continue;
            JsonObject body=lookup.getAsJsonObject(hash);String project=ModrinthService.str(body,"project_id");var version=ModrinthService.parseVersion(body);
            if(project.isBlank()||version.id().isBlank())continue;
            Found found=new Found(entry,project,version);byKey.put(entry.key(),found);projects.computeIfAbsent(project,k->new ArrayList<>()).add(found);
        }
        Map<String,List<ModrinthVersion>> versions=new HashMap<>();
        Map<String,Choice> choices=new LinkedHashMap<>();ArrayDeque<String> queue=new ArrayDeque<>();int unknown=0;
        for(var entry:entries){
            if(selected!=null&&!selected.contains(entry.key()))continue;
            if(PackMods.clientRuntime(entry.path()))continue;
            Found current=byKey.get(entry.key());if(current==null){unknown++;continue;}
            if(projects.get(current.project()).size()!=1)throw new Failure("modops.duplicateProject",entry.filename());
            ModrinthVersion next=latest(current.project(),pack,versions);
            if(newer(next,current.version())){choices.put(current.project(),new Choice(current.project(),next,entry.enabled()));queue.add(current.project());}
        }
        if(selected!=null&&!entries.stream().map(PackMods.Entry::key).collect(java.util.stream.Collectors.toSet()).containsAll(selected))throw new Failure("modops.filesChanged");
        Set<String> expanded=new HashSet<>();
        while(!queue.isEmpty()){
            interrupted();if(choices.size()>512)throw new Failure("modops.dependencies");
            String id=queue.remove();if(!expanded.add(id))continue;Choice parent=choices.get(id);
            for(var dependency:parent.version().dependencies()){
                if(!dependency.dependencyType().equals("required"))continue;
                String project=dependency.projectId();ModrinthVersion pinned=null;
                if(!dependency.versionId().isBlank()){
                    JsonObject body=api.version(dependency.versionId());String actual=ModrinthService.str(body,"project_id");
                    if(!project.isBlank()&&!project.equals(actual))throw new Failure("modops.dependencies");
                    project=actual;pinned=ModrinthService.parseVersion(body);
                    if(!compatible(pinned,pack))throw new Failure("modops.noCompatible");
                }
                if(project.isBlank())throw new Failure("modops.dependencies");
                List<Found> installed=projects.getOrDefault(project,List.of());
                if(installed.size()>1)throw new Failure("modops.duplicateProject",project);
                Found current=installed.isEmpty()?null:installed.getFirst();
                Choice chosen=choices.get(project);
                if(parent.enabled()&&current!=null&&!current.entry().enabled())throw new Failure("modops.disabledDependency",current.entry().filename());
                if(chosen!=null){
                    if(pinned!=null&&!chosen.version().id().equals(pinned.id()))throw new Failure("modops.dependencies");
                    if(parent.enabled()&&!chosen.enabled()){choices.put(project,new Choice(project,chosen.version(),true));expanded.remove(project);queue.add(project);}
                    continue;
                }
                if(current!=null&&compatible(current.version(),pack)&&(pinned==null||pinned.id().equals(current.version().id())))continue;
                ModrinthVersion target=pinned==null?latest(project,pack,versions):pinned;
                if(current!=null&&!newer(target,current.version()))throw new Failure("modops.dependencies");
                choices.put(project,new Choice(project,target,current!=null?current.entry().enabled():parent.enabled()));queue.add(project);
            }
        }
        // Validate both updated/new dependencies and untouched active dependents.
        Map<String,ModrinthVersion> finalActive=new LinkedHashMap<>();
        for(var installed:byKey.values())if(installed.entry().enabled())finalActive.put(installed.project(),installed.version());
        for(var choice:choices.values())if(choice.enabled())finalActive.put(choice.project(),choice.version());
        for(var entry:finalActive.entrySet())for(var edge:entry.getValue().dependencies()){
            String project=edge.projectId();
            if(project.isBlank()&&!edge.versionId().isBlank())project=ModrinthService.str(api.version(edge.versionId()),"project_id");
            if(!choices.containsKey(entry.getKey())&&!choices.containsKey(project))continue;
            ModrinthVersion target=finalActive.get(project);
            if(edge.dependencyType().equals("required")&&(target==null||(!edge.versionId().isBlank()&&!target.id().equals(edge.versionId()))))throw new Failure("modops.dependencies");
            if(edge.dependencyType().equals("incompatible")&&target!=null&&(edge.versionId().isBlank()||target.id().equals(edge.versionId())))throw new Failure("modops.dependencies");
        }
        List<Change> changes=new ArrayList<>();Set<String> destinations=new HashSet<>();
        for(var choice:choices.values()){
            var file=ModrinthService.primaryFile(choice.version());validate(file);
            List<Found> old=projects.getOrDefault(choice.project(),List.of());
            String destination=(choice.enabled()?"mods/":"disabled_mods/")+file.filename();
            if(!destinations.add(destination.toLowerCase(Locale.ROOT)))throw new Failure("modops.nameConflict");
            List<String> oldKeys=old.stream().map(f->f.entry().key()).toList();
            if(original.keySet().stream().anyMatch(k->k.equalsIgnoreCase(destination)&&!oldKeys.contains(k)))throw new Failure("modops.nameConflict");
            if(Files.exists(mods.root(pack).resolve(destination),LinkOption.NOFOLLOW_LINKS)&&!oldKeys.contains(destination))throw new Failure("modops.nameConflict");
            String title=old.isEmpty()?choice.project():old.getFirst().entry().filename();
            changes.add(new Change(choice.project(),title,old.isEmpty()?"":old.getFirst().version().versionNumber(),choice.version().versionNumber(),choice.enabled(),oldKeys,file));
        }
        return new Plan(pack.storageId(),pack.name,pack.mcVersion,pack.loader,original,changes,unknown);
    }
    private static void validate(ModrinthFile file)throws IOException{
        String name=file.filename();
        if(name==null||name.isBlank()||!name.toLowerCase(Locale.ROOT).endsWith(".jar")||name.contains("/")||name.contains((char)92+"")||name.contains(":")||!Path.of(name).getFileName().toString().equals(name)
                ||file.sha1()==null||!file.sha1().matches("[a-fA-F0-9]{40}")||file.size()<0)throw new Failure("modops.invalidUpdate");
    }
    public void apply(Modpack pack,Plan plan,LongConsumer progress)throws IOException,InterruptedException{apply(pack,plan,progress,null);}
    public void apply(Modpack pack,Plan plan,LongConsumer progress,Runnable beforeCommit)throws IOException,InterruptedException{
        if(!pack.operation.compareAndSet(false,true))throw new Failure("ux.working");
        Path staging=null,backup=null;ModHistory history=new ModHistory(manager.paths());
        try{
            if(pack.busy||pack.sessionStart>0)throw new Failure("ux.closeGame");
            if(!plan.id().equals(pack.storageId())||!plan.name().equals(pack.name)||!plan.minecraft().equals(pack.mcVersion)||!plan.loader().equals(pack.loader)
                    ||!plan.original().equals(mods.fingerprint(pack)))throw new Failure("modops.filesChanged");
            if(plan.changes().isEmpty())return;
            staging=Files.createTempDirectory(manager.paths().root(),"mod-update-");
            Map<Change,Path> downloaded=new LinkedHashMap<>();long complete=0;
            for(var change:plan.changes()){
                interrupted();validate(change.file());Path target=staging.resolve(Integer.toString(downloaded.size())+".jar");long base=complete;
                ModrinthService.download(change.file(),target,progress==null?null:n->progress.accept(base+n));
                if(Files.size(target)!=change.file().size())throw new Failure("modops.invalidUpdate");
                downloaded.put(change,target);complete+=change.file().size();
            }
            interrupted();
            if(!plan.original().equals(mods.fingerprint(pack)))throw new Failure("modops.filesChanged");
            // Refuse a second copy of the same Fabric mod even when a manually added JAR was unknown to Modrinth.
            Set<String> removed=plan.changes().stream().flatMap(c->c.oldKeys().stream()).collect(java.util.stream.Collectors.toSet());
            Map<Boolean,Set<String>> ids=Map.of(true,new HashSet<>(),false,new HashSet<>());
            for(var entry:mods.list(pack)){if(removed.contains(entry.key()))continue;String id=ModrinthService.str(PackMods.metadata(entry.path()),"id");if(!id.isBlank())ids.get(entry.enabled()).add(id);}
            for(var entry:downloaded.entrySet()){
                String id=ModrinthService.str(PackMods.metadata(entry.getValue()),"id");
                if(!id.isBlank()&&!ids.get(entry.getKey().enabled()).add(id))throw new Failure("modops.duplicateProject",id);
            }
            for(var change:plan.changes()){
                String key=(change.enabled()?"mods/":"disabled_mods/")+change.file().filename();
                if(Files.exists(mods.root(pack).resolve(key),LinkOption.NOFOLLOW_LINKS)&&!change.oldKeys().contains(key))throw new Failure("modops.nameConflict");
            }
            if(beforeCommit!=null)beforeCommit.run();
            backup=history.snapshot(pack);
            for(var entry:downloaded.entrySet()){
                Change change=entry.getKey();Path destination=mods.root(pack).resolve(change.enabled()?"mods":"disabled_mods").resolve(change.file().filename());
                if(Files.isSymbolicLink(destination.getParent()))throw new Failure("modops.filesChanged");
                for(String key:change.oldKeys()){
                    PackMods.Entry old=mods.find(pack,key);Files.delete(old.path());
                    String oldName=old.filename();pack.featureJars.replaceAll((feature,value)->value.equals(oldName)?change.file().filename():value);
                }
                Files.createDirectories(destination.getParent());Files.copy(entry.getValue(),destination);
            }
            manager.refreshMods(pack);manager.save();history.committed(pack,backup);
        }catch(IOException|InterruptedException|RuntimeException failure){
            if(backup!=null){try{history.restore(pack,backup);manager.refreshMods(pack);manager.save();}catch(Exception rollback){failure.addSuppressed(rollback);}}
            throw failure;
        }finally{
            try{if(staging!=null){try(var files=Files.list(staging)){for(Path file:files.toList())Files.deleteIfExists(file);}Files.deleteIfExists(staging);}}
            finally{pack.operation.set(false);}
        }
    }
}
