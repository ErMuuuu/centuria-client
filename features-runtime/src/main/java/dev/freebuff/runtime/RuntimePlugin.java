package dev.freebuff.runtime;

import java.util.*;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.extensibility.*;

/** Small hooks are selected from the actual class and method shapes at load time. */
public final class RuntimePlugin implements IMixinConfigPlugin, Opcodes {
    private static final String HOOK="dev/freebuff/runtime/RuntimeHooks";
    public void onLoad(String name){RuntimeHooks.init();}
    public String getRefMapperConfig(){return null;}
    public boolean shouldApplyMixin(String target,String mixin){
        String version=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
        boolean legacy=false;try{String[] parts=version.split("\\.");legacy=parts.length>1&&parts[0].equals("1")&&Integer.parseInt(parts[1])<14;}catch(NumberFormatException ignored){}
        if(!target.startsWith("net.minecraft.class_"))return true;
        String simple=target.substring(target.lastIndexOf('.')+1);
        return legacy?named(simple,"class_1600","class_524","class_864","class_385","class_1957","class_1848")
                :named(simple,"class_2535","class_644","class_310","class_312","class_329","class_757","class_4184","class_1297","class_7172","class_433","class_437","class_4264","class_347","class_357","class_350","class_342");
    }
    public void acceptTargets(Set<String> own,Set<String> other){}
    public List<String> getMixins(){
        String namespace=net.fabricmc.loader.api.FabricLoader.getInstance().getMappingResolver().getCurrentRuntimeNamespace();
        if(namespace.equals("named"))return Collections.singletonList("NamedTargets");
        ClassLoader loader=getClass().getClassLoader();
        if(loader.getResource("net/minecraft/client/Minecraft.class")!=null){List<String> mixins=new ArrayList<String>();mixins.add("OfficialTargets");if(loader.getResource("net/caffeinemc/mods/sodium/client/gui/widgets/AbstractWidget.class")!=null)mixins.add("SodiumThemeTarget");if(loader.getResource("me/flashyreese/mods/reeses_sodium_options/client/gui/widget/BaseWidget.class")!=null)mixins.add("ReeseThemeTarget");if(loader.getResource("de/dafuqs/paginatedadvancements/client/PaginatedAdvancementScreen.class")!=null)mixins.add("PaginatedThemeTarget");return mixins;}
        String version=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
        boolean legacy=false;try{String[] parts=version.split("\\.");legacy=parts.length>1&&parts[0].equals("1")&&Integer.parseInt(parts[1])<14;}catch(NumberFormatException ignored){}
        if(legacy)return Collections.singletonList("LegacyTargets");
        List<String> targets=new ArrayList<String>();targets.add("ModernTargets");
        if(loader.getResource("net/minecraft/class_7172.class")!=null)targets.add("OptionTarget");
        return targets;
    }
    public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    private static boolean named(String value,String... names){for(String name:names)if(value.equals(name))return true;return false;}
    private static MethodInsnNode call(String name,String descriptor){return new MethodInsnNode(INVOKESTATIC,HOOK,name,descriptor,false);}
    private static void conditional(MethodNode method,InsnList code){
        LabelNode proceed=new LabelNode();code.add(new JumpInsnNode(IFEQ,proceed));code.add(new InsnNode(RETURN));code.add(proceed);code.add(new FrameNode(F_SAME,0,null,0,null));method.instructions.insert(code);
    }
    public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){
        String simple=node.name.substring(node.name.lastIndexOf('/')+1);
        boolean client=named(simple,"class_310","class_1600","MinecraftClient","Minecraft");
        boolean hud=named(simple,"class_329","InGameHud","Hud");
        boolean mouse=named(simple,"class_312","Mouse","MouseHandler");
        boolean renderer=named(simple,"class_757","class_524","GameRenderer");
        boolean camera=named(simple,"class_4184","Camera");
        boolean entity=named(simple,"class_1297","class_864","Entity");
        boolean option=named(simple,"class_7172","SimpleOption","OptionInstance");
        boolean menu=named(simple,"class_433","class_385","GameMenuScreen","PauseScreen");
        boolean calculatedFov=camera&&node.methods.stream().anyMatch(m->m.name.equals("calculateFov")&&m.desc.equals("(F)F"));
        boolean baseScreen=named(simple,"Screen","class_437");
        boolean settingsButton=named(simple,"AbstractButton","PressableWidget","class_4264");
        boolean settingsLock=named(simple,"LockIconButton","LockButtonWidget","class_347");
        boolean settingsSlider=named(simple,"AbstractSliderButton","SliderWidget","class_357");
        boolean settingsList=named(simple,"AbstractSelectionList","EntryListWidget","class_350");
        boolean settingsEdit=named(simple,"EditBox","TextFieldWidget","class_342");
        boolean modWidget=node.name.equals("net/caffeinemc/mods/sodium/client/gui/widgets/AbstractWidget")||node.name.equals("me/flashyreese/mods/reeses_sodium_options/client/gui/widget/BaseWidget");
        if(named(simple,"ClientConnection","Connection","NetworkManager","class_2535","class_1957","MultiplayerServerListPinger","ServerStatusPinger","class_644","class_1848"))RuntimeProxyTransform.apply(node);
        for(MethodNode method:node.methods){
            if(modWidget&&named(method.name,"drawRect","drawBorder","border")&&Type.getArgumentTypes(method.desc).length==6){int slot=(method.access&ACC_STATIC)!=0?5:6;InsnList color=new InsnList();color.add(new VarInsnNode(ILOAD,slot));color.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","modColor","(I)I",false));color.add(new VarInsnNode(ISTORE,slot));method.instructions.insert(color);RuntimeHooks.hook("settings-mod-palette");}
            if(modWidget&&named(method.name,"drawString","drawCenteredString")&&Type.getArgumentTypes(method.desc).length==5){InsnList color=new InsnList();color.add(new VarInsnNode(ILOAD,5));color.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","modTextColor","(I)I",false));color.add(new VarInsnNode(ISTORE,5));method.instructions.insert(color);}
            if(node.name.equals("de/dafuqs/paginatedadvancements/client/PaginatedAdvancementScreen")&&method.name.equals("drawFrame")&&Type.getArgumentTypes(method.desc).length==5){InsnList skin=new InsnList();skin.add(new VarInsnNode(ALOAD,1));for(int i=2;i<=5;i++)skin.add(new VarInsnNode(ILOAD,i));skin.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","advancementFrame","(Ljava/lang/Object;IIII)Z",false));conditional(method,skin);RuntimeHooks.hook("advancements-frame");}
            if(simple.equals("AdvancementsScreen")&&method.name.equals("extractWindow")&&Type.getArgumentTypes(method.desc).length==3){
                AbstractInsnNode last=null;for(AbstractInsnNode ins:method.instructions.toArray())if(ins instanceof MethodInsnNode&&((MethodInsnNode)ins).name.equals("blit")){last=ins;break;}
                if(last!=null){AbstractInsnNode after=last.getNext();while(method.instructions.getFirst()!=after)method.instructions.remove(method.instructions.getFirst());InsnList skin=new InsnList();skin.add(new VarInsnNode(ALOAD,0));skin.add(new VarInsnNode(ALOAD,1));skin.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","fixedAdvancementFrame","(Ljava/lang/Object;Ljava/lang/Object;)V",false));method.instructions.insert(skin);RuntimeHooks.hook("advancements-frame");}
            }
            if(simple.equals("AdvancementsScreen")||simple.equals("PaginatedAdvancementScreen"))for(AbstractInsnNode ins:method.instructions.toArray())if(ins instanceof LdcInsnNode&&Integer.valueOf(-12566464).equals(((LdcInsnNode)ins).cst))((LdcInsnNode)ins).cst=Integer.valueOf(0xFFE5EBF2);
            if((method.access&(ACC_STATIC|ACC_ABSTRACT))!=0)continue;
            Type result=Type.getReturnType(method.desc);Type[] args=Type.getArgumentTypes(method.desc);
            if(hud&&result.getSort()==Type.VOID&&args.length>0&&args[0].getSort()==Type.OBJECT&&named(method.name,"renderCrosshair","extractCrosshair","method_1736")){
                InsnList custom=new InsnList();custom.add(new VarInsnNode(ALOAD,1));custom.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeCrosshair","render","(Ljava/lang/Object;)Z",false));conditional(method,custom);RuntimeHooks.hook("custom-crosshair");
            }
            if(hud&&result.getSort()==Type.VOID&&args.length==2&&args[0].getSort()==Type.OBJECT&&named(method.name,"render","method_1753","extractRenderState")){
                for(AbstractInsnNode instruction:method.instructions.toArray())if(instruction.getOpcode()==RETURN){InsnList draw=new InsnList();draw.add(new VarInsnNode(ALOAD,1));draw.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeHud","paint","(Ljava/lang/Object;)V",false));method.instructions.insertBefore(instruction,draw);}RuntimeHooks.hook("hud-render");
            }
            if(mouse&&result.getSort()==Type.VOID&&named(method.name,"onMouseButton","method_1601","onButton")){
                InsnList event=new InsnList();
                if(method.desc.equals("(JIII)V")){event.add(new VarInsnNode(ILOAD,3));event.add(new VarInsnNode(ILOAD,4));event.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeHud","mouse","(II)V",false));}
                else if(args.length==3&&args[0].getSort()==Type.LONG&&args[1].getSort()==Type.OBJECT&&args[2].getSort()==Type.INT){event.add(new VarInsnNode(ALOAD,3));event.add(new VarInsnNode(ILOAD,4));event.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeHud","mouseInfo","(Ljava/lang/Object;I)V",false));}
                if(event.size()>0){method.instructions.insert(event);RuntimeHooks.hook("hud-cps-input");}
            }
            boolean graphicsArgs=args.length==4&&args[0].getSort()==Type.OBJECT&&args[1].getSort()==Type.INT&&args[2].getSort()==Type.INT&&args[3].getSort()==Type.FLOAT;
            if(baseScreen&&result.getSort()==Type.VOID&&named(method.name,"blur","applyBlur","method_48267","method_57734","renderBackground","extractBackground","method_25420")){
                InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));
                code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimePauseMenu","suppressBackground","(Ljava/lang/Object;)Z",false));conditional(method,code);RuntimeHooks.hook("pause-no-blur");
            }
            if(renderer&&result.getSort()==Type.VOID&&named(method.name,"renderBlur","processBlurEffect","method_57796")){
                InsnList code=new InsnList();code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimePauseMenu","suppressCurrentBlur","()Z",false));conditional(method,code);RuntimeHooks.hook("pause-no-blur");
            }
            if(baseScreen&&graphicsArgs&&named(method.name,"extractRenderStateWithTooltipAndSubtitles","renderWithTooltip","method_47413")){
                InsnList begin=new InsnList();begin.add(new VarInsnNode(ALOAD,0));begin.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","begin","(Ljava/lang/Object;)V",false));method.instructions.insert(begin);
                AbstractInsnNode background=null;for(AbstractInsnNode ins:method.instructions.toArray())if(ins instanceof MethodInsnNode&&named(((MethodInsnNode)ins).name,"extractBackground","renderBackground","method_25420")){background=ins;break;}
                InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(ALOAD,1));code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","frame","(Ljava/lang/Object;Ljava/lang/Object;)V",false));if(background==null)method.instructions.insert(code);else method.instructions.insert(background,code);RuntimeHooks.hook("settings-frame");
            }
            String skin=null;
            if(baseScreen&&graphicsArgs&&named(method.name,"extractBackground","renderBackground","method_25420"))skin="background";
            if(settingsButton&&args.length==1&&args[0].getSort()==Type.OBJECT&&named(method.name,"extractDefaultSprite"))skin="button";
            if((settingsButton||settingsLock)&&graphicsArgs&&named(method.name,"renderWidget","renderButton","method_48579","extractContents"))skin="control";
            if(settingsSlider&&graphicsArgs&&named(method.name,"extractWidgetRenderState","renderWidget","renderButton","method_48579"))skin="slider";
            if(skin!=null&&result.getSort()==Type.VOID){InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(ALOAD,1));code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme",skin,"(Ljava/lang/Object;Ljava/lang/Object;)Z",false));conditional(method,code);RuntimeHooks.hook("settings-"+skin);}
            if(settingsList&&args.length==1&&args[0].getSort()==Type.OBJECT&&named(method.name,"extractListBackground","extractListSeparators")){
                InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(ALOAD,1));code.add(new InsnNode(method.name.equals("extractListSeparators")?ICONST_1:ICONST_0));code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","list","(Ljava/lang/Object;Ljava/lang/Object;Z)Z",false));conditional(method,code);RuntimeHooks.hook("settings-list");
            }
            if(settingsEdit&&graphicsArgs&&method.name.equals("extractWidgetRenderState"))for(AbstractInsnNode ins:method.instructions.toArray())if(ins.getOpcode()==RETURN){InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(ALOAD,1));code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeSettingsTheme","edit","(Ljava/lang/Object;Ljava/lang/Object;)V",false));method.instructions.insertBefore(ins,code);}
            if(client&&method.desc.equals("()V")&&named(method.name,"tick","method_1574","method_2954")){
                InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(call("tick","(Ljava/lang/Object;)V"));method.instructions.insert(code);RuntimeHooks.hook("tick");
            }
            if(((renderer||camera)&&!calculatedFov&&named(method.name,"getFov","method_3196","method_1327")||calculatedFov&&method.name.equals("calculateFov")&&method.desc.equals("(F)F"))&&(result.getSort()==Type.FLOAT||result.getSort()==Type.DOUBLE)){
                for(AbstractInsnNode instruction:method.instructions.toArray())if(instruction.getOpcode()==DRETURN||instruction.getOpcode()==FRETURN){
                    InsnList code=new InsnList();boolean f=instruction.getOpcode()==FRETURN;if(f)code.add(new InsnNode(F2D));code.add(call("fov","(D)D"));if(f)code.add(new InsnNode(D2F));method.instructions.insertBefore(instruction,code);
                }RuntimeHooks.hook("zoom");
            }
            if(renderer&&result.getSort()==Type.VOID&&named(method.name,"tiltViewWhenHurt","bobHurt","bobViewWhenHurt","method_3198","method_1336")){
                InsnList code=new InsnList();code.add(call("noHurt","()Z"));conditional(method,code);RuntimeHooks.hook("nohurtcam");
            }
            if(camera&&method.desc.equals("(FF)V")&&named(method.name,"setRotation","method_19325")){
                InsnList code=new InsnList();code.add(new VarInsnNode(FLOAD,1));code.add(call("yaw","(F)F"));code.add(new VarInsnNode(FSTORE,1));code.add(new VarInsnNode(FLOAD,2));code.add(call("pitch","(F)F"));code.add(new VarInsnNode(FSTORE,2));method.instructions.insert(code);RuntimeHooks.hook("camera");
            }
            if(entity&&named(method.name,"turn","changeLookDirection","increaseTransforms","method_5872","method_2534")&&(method.desc.equals("(DD)V")||method.desc.equals("(FF)V"))){
                boolean doubles=args[0].getSort()==Type.DOUBLE;InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(doubles?DLOAD:FLOAD,1));if(!doubles)code.add(new InsnNode(F2D));code.add(new VarInsnNode(doubles?DLOAD:FLOAD,doubles?3:2));if(!doubles)code.add(new InsnNode(F2D));code.add(call("turn","(Ljava/lang/Object;DD)Z"));conditional(method,code);RuntimeHooks.hook("mouse");
            }
            if(option&&method.desc.equals("()Ljava/lang/Object;")&&named(method.name,"get","getValue","method_41753")){
                for(AbstractInsnNode instruction:method.instructions.toArray())if(instruction.getOpcode()==ARETURN){InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new InsnNode(SWAP));code.add(call("option","(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"));method.instructions.insertBefore(instruction,code);}RuntimeHooks.hook("gamma");
            }
            if(renderer&&method.desc.equals("(F)V")&&named(method.name,"transformCamera","method_1340")){
                InsnList before=new InsnList();before.add(call("legacyCameraBegin","()V"));method.instructions.insert(before);
                for(AbstractInsnNode instruction:method.instructions.toArray())if(instruction.getOpcode()==RETURN)method.instructions.insertBefore(instruction,call("legacyCameraEnd","()V"));RuntimeHooks.hook("camera");
            }
            if(menu&&method.desc.equals("()V")&&named(method.name,"init","method_25426","method_1044")){
                for(AbstractInsnNode instruction:method.instructions.toArray())if(instruction.getOpcode()==RETURN){InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(call("pauseMenu","(Ljava/lang/Object;)V"));method.instructions.insertBefore(instruction,code);}RuntimeHooks.hook("menu");
            }
            if(menu&&result.getSort()==Type.VOID&&args.length==4&&args[0].getSort()==Type.OBJECT&&args[1].getSort()==Type.INT&&args[2].getSort()==Type.INT&&args[3].getSort()==Type.FLOAT&&named(method.name,"render","method_25394","extractRenderState")){
                InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(ALOAD,1));code.add(new VarInsnNode(ILOAD,2));code.add(new VarInsnNode(ILOAD,3));code.add(new VarInsnNode(FLOAD,4));code.add(call("pausePaint","(Ljava/lang/Object;Ljava/lang/Object;IIF)Z"));conditional(method,code);RuntimeHooks.hook("pause-design");
            }
            // Legacy pause screens dispatch buttons through an overridable method.
            if(menu&&result.getSort()==Type.VOID&&args.length==1&&named(method.name,"buttonClicked","method_1027")){
                InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(ALOAD,1));code.add(call("legacyClick","(Ljava/lang/Object;Ljava/lang/Object;)Z"));conditional(method,code);
            }
            method.maxStack=Math.max(method.maxStack,10);
        }
    }
}
