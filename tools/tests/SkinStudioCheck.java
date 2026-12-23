package dev.freebuff.runtime;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.Principal;
import java.security.cert.Certificate;
import java.util.*;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import javax.net.ssl.HttpsURLConnection;

public final class SkinStudioCheck {
 static int checks;static final UUID ID=UUID.fromString("00000000-0000-0000-0000-000000000001");static final String TOKEN="synthetic-test-token-never-real";
 static void require(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 interface Action{void run()throws Exception;}
 static void rejects(Action a)throws Exception{try{a.run();throw new AssertionError("Expected refusal");}catch(IOException expected){checks++;}}
 static void fails(RuntimeSkinService.Code code,Action a)throws Exception{try{a.run();throw new AssertionError("Expected failure "+code);}catch(RuntimeSkinService.Failure f){require(f.code==code,"Expected "+code+", got "+f.code);require(!f.toString().contains(TOKEN),"Failure is redacted");}}
 static byte[] png(int width,int height)throws Exception{BufferedImage im=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);for(int y=0;y<height;y++)for(int x=0;x<width;x++)im.setRGB(x,y,(x>=32&&y<16?0:0xff000000)|((x*17&255)<<16)|((y*13&255)<<8)|((x+y)*7&255));ByteArrayOutputStream out=new ByteArrayOutputStream();ImageIO.write(im,"png",out);return out.toByteArray();}
 static byte[] chunk(String type,byte[] data)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();DataOutputStream d=new DataOutputStream(out);d.writeInt(data.length);byte[] name=type.getBytes(StandardCharsets.US_ASCII);d.write(name);d.write(data);CRC32 crc=new CRC32();crc.update(name);crc.update(data);d.writeInt((int)crc.getValue());return out.toByteArray();}
 static JsonObject profile(boolean slim){JsonObject out=new JsonObject();out.addProperty("id",ID.toString().replace("-",""));JsonArray skins=new JsonArray();JsonObject skin=new JsonObject();skin.addProperty("state","ACTIVE");skin.addProperty("variant",slim?"SLIM":"CLASSIC");skins.add(skin);out.add("skins",skins);return out;}
 static final class Fake extends HttpsURLConnection {
  int code=200;byte[] reply=profile(false).toString().getBytes(StandardCharsets.UTF_8);ByteArrayOutputStream body=new ByteArrayOutputStream();boolean closed;
  Fake(URL url){super(url);}public void disconnect(){closed=true;}public boolean usingProxy(){return false;}public void connect(){}public String getCipherSuite(){return "TEST";}public Certificate[] getLocalCertificates(){return null;}public Certificate[] getServerCertificates(){return null;}public Principal getPeerPrincipal(){return null;}public Principal getLocalPrincipal(){return null;}
  public int getResponseCode(){return code;}public InputStream getInputStream(){return new ByteArrayInputStream(reply);}public OutputStream getOutputStream(){return body;}
 }
 public static final class User {public UUID getProfileId(){return ID;}public String getAccessToken(){return TOKEN;}}
 public static final class ModernClient {public User getUser(){return new User();}}
 public static final class YarnUser {public UUID method_44717(){return ID;}public String method_1674(){return TOKEN;}}
 public static final class YarnClient {public YarnUser method_1548(){return new YarnUser();}}
 public static void main(String[] args)throws Exception{
  byte[] original=png(64,64);SkinImage modern=SkinImage.decode(original),legacy=SkinImage.decode(png(64,32));require(!modern.legacy&&legacy.legacy,"Both official dimensions supported");
  for(int[] size:new int[][]{{32,32},{128,128},{64,48},{1,64}})rejects(()->SkinImage.decode(png(size[0],size[1])));
  rejects(()->SkinImage.decode(new byte[24]));rejects(()->SkinImage.decode(new byte[SkinImage.LIMIT+1]));byte[] broken=original.clone();broken[broken.length-2]^=1;rejects(()->SkinImage.decode(broken));rejects(()->SkinImage.decode(Arrays.copyOf(original,original.length-1)));
  ByteArrayOutputStream withMeta=new ByteArrayOutputStream();withMeta.write(original,0,33);withMeta.write(chunk("tEXt","private metadata must be removed".getBytes(StandardCharsets.UTF_8)));withMeta.write(original,33,original.length-33);SkinImage stripped=SkinImage.decode(withMeta.toByteArray());require(!new String(stripped.png(),StandardCharsets.ISO_8859_1).contains("private metadata"),"Ancillary metadata removed before upload");byte[] copy=modern.png();copy[0]=0;require(modern.png()[0]==(byte)137,"Encoded bytes defensively copied");
  require((legacy.preview.getRGB(20,52)>>>24)==255,"Legacy limb normalized and opaque");
  for(boolean slim:new boolean[]{false,true})for(int angle=-180;angle<=180;angle+=45){SkinPreview p=SkinPreview.render(modern,slim,104,156,angle);long colored=Arrays.stream(p.pixels).filter(v->v!=0).count();require(colored>800&&colored<p.pixels.length,"3D model fills bounded preview at angle "+angle);require(p.width==104&&p.height==156,"Preview size stable");}
  SkinPreview classic=SkinPreview.render(modern,false,104,156,0),slim=SkinPreview.render(modern,true,104,156,0);require(!Arrays.equals(classic.pixels,slim.pixels),"Slim geometry differs from Classic");require(Arrays.stream(classic.pixels).filter(v->v!=0).count()>Arrays.stream(slim.pixels).filter(v->v!=0).count(),"Slim arms are narrower");
  for(int[] size:new int[][]{{260,190},{320,240},{480,270},{640,360},{1280,720},{1920,1080}}){SkinStudioLayout l=new SkinStudioLayout(size[0],size[1]);require(l.left>=0&&l.top>=0&&l.left+l.width<=size[0]&&l.top+l.height<=size[1],"Panel inside GUI viewport");require(l.x>=l.previewX+l.previewW+10&&l.x+l.contentW<=l.left+l.width-10,"Columns separated");require(l.previewY+l.previewH<l.footer-15&&l.footer+20<l.top+l.height,"Controls/footer separated");}
  RuntimeSkinService.Session session=new RuntimeSkinService.Session(TOKEN,ID);require(RuntimeSkinService.capture(new ModernClient()).same(session),"26.3 session mapping");require(RuntimeSkinService.capture(new YarnClient()).same(session),"Intermediary session mapping");require(!session.toString().contains(TOKEN)&&!session.toString().contains(ID.toString()),"Session string redacted");fails(RuntimeSkinService.Code.SESSION,()->RuntimeSkinService.capture(new Object()));fails(RuntimeSkinService.Code.SESSION,()->new RuntimeSkinService.Session("0",ID));fails(RuntimeSkinService.Code.SESSION,()->new RuntimeSkinService.Session(TOKEN+"\r\nHeader: injected",ID));
  RuntimeSkinService.Source source=()->session;final int[] reads={0},uploads={0};
  RuntimeSkinService.Transport transport=new RuntimeSkinService.Transport(){public JsonObject profile(RuntimeSkinService.Session s){reads[0]++;return SkinStudioCheck.profile(false);}public JsonObject upload(RuntimeSkinService.Session s,byte[] data,boolean slim){uploads[0]++;require(data[0]==(byte)137,"Only validated PNG bytes uploaded");return SkinStudioCheck.profile(slim);}};
  RuntimeSkinService.apply(source,modern,false,transport);RuntimeSkinService.apply(source,modern,true,transport);require(reads[0]==2&&uploads[0]==2,"Profile verified before each explicit upload");fails(RuntimeSkinService.Code.REJECTED,()->RuntimeSkinService.apply(source,legacy,true,transport));require(uploads[0]==2,"Legacy Slim rejected before request");
  RuntimeSkinService.Transport wrong=new RuntimeSkinService.Transport(){public JsonObject profile(RuntimeSkinService.Session s){JsonObject p=SkinStudioCheck.profile(false);p.addProperty("id",UUID.randomUUID().toString());return p;}public JsonObject upload(RuntimeSkinService.Session s,byte[] data,boolean slim){throw new AssertionError("Wrong-account upload");}};fails(RuntimeSkinService.Code.OWNERSHIP,()->RuntimeSkinService.apply(source,modern,false,wrong));
  int[] calls={0};fails(RuntimeSkinService.Code.CANCELLED,()->RuntimeSkinService.apply(()->++calls[0]==1?session:new RuntimeSkinService.Session(TOKEN,UUID.randomUUID()),modern,false,transport));require(uploads[0]==2,"Session change stops upload");
  for(int code:new int[]{200,204,302,400,401,403,404,429,500}){
   final Fake[] current={null};RuntimeSkinService.Official official=new RuntimeSkinService.Official(url->{require(url.toString().equals("https://api.minecraftservices.com/minecraft/profile")||url.toString().equals("https://api.minecraftservices.com/minecraft/profile/skins"),"Bearer target is fixed official HTTPS origin");Fake f=new Fake(url);f.code=code;if(code==204)f.reply=new byte[0];current[0]=f;return f;});
   if(code==200){JsonObject result=official.upload(session,stripped.png(),false);require(result.has("skins"),"Upload response parsed");String body=new String(current[0].body.toByteArray(),StandardCharsets.ISO_8859_1);require(body.contains("name=\"variant\"\r\n\r\nclassic")&&body.contains("filename=\"skin.png\"")&&!body.contains("private metadata"),"Multipart body/model/metadata correct");require(current[0].getRequestMethod().equals("POST")&&current[0].getRequestProperty("Authorization").equals("Bearer "+TOKEN),"Authorization only set on fixed request");require(!current[0].getInstanceFollowRedirects(),"Token-bearing redirects disabled");require(current[0].getConnectTimeout()>0&&current[0].getReadTimeout()>0,"Request timeouts configured");}
   else if(code==204)require(official.upload(session,modern.png(),false)==null,"Empty successful response requires confirmation fetch");
   else{RuntimeSkinService.Code expected=code==401?RuntimeSkinService.Code.SESSION:code==403||code==404?RuntimeSkinService.Code.OWNERSHIP:code==429?RuntimeSkinService.Code.RATE_LIMIT:code==400?RuntimeSkinService.Code.REJECTED:RuntimeSkinService.Code.CONFIRMATION;fails(expected,()->official.upload(session,modern.png(),false));}
   require(current[0].closed,"Connection closed for every response status");
  }
  RuntimeSkinService.Official oversized=new RuntimeSkinService.Official(url->{Fake f=new Fake(url);f.reply=new byte[131073];return f;});fails(RuntimeSkinService.Code.NETWORK,()->oversized.profile(session));
  RuntimeSkinService.Transport empty=new RuntimeSkinService.Transport(){public JsonObject profile(RuntimeSkinService.Session s){return SkinStudioCheck.profile(false);}public JsonObject upload(RuntimeSkinService.Session s,byte[] data,boolean slim){return null;}};RuntimeSkinService.apply(source,modern,false,empty);checks++;fails(RuntimeSkinService.Code.CONFIRMATION,()->RuntimeSkinService.apply(source,modern,true,empty));
  Path dir=Files.createTempDirectory("centuria-skin-png-");try{Path f=dir.resolve("skin.png");Files.write(f,original);require(!SkinImage.read(f).legacy,"File selection reads valid PNG");Files.write(f,new byte[SkinImage.LIMIT+1]);rejects(()->SkinImage.read(f));}finally{try(java.util.stream.Stream<Path> paths=Files.walk(dir)){for(Path p:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
  System.out.println("PASS: "+checks+" in-game skin PNG, 3D preview, layout, game-session, account guard and official-upload protocol checks");
 }
}
