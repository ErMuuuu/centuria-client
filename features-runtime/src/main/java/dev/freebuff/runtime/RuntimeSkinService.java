package dev.freebuff.runtime;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Uses only the running game's Microsoft Minecraft session; never reads launcher credentials. */
final class RuntimeSkinService {
 enum Code { SESSION,OWNERSHIP,NETWORK,RATE_LIMIT,REJECTED,CONFIRMATION,CANCELLED }
 static final class Failure extends IOException {final Code code;Failure(Code code){super("Skin operation: "+code.name());this.code=code;}}
 static final class Session {
  private final String token;final UUID id;
  Session(String token,UUID id)throws Failure{if(token==null||token.length()<16||token.length()>16384||!token.matches("[A-Za-z0-9._~+/=\\-]+")||id==null)throw new Failure(Code.SESSION);this.token=token;this.id=id;}
  boolean same(Session other){return other!=null&&id.equals(other.id)&&token.equals(other.token);}
  public String toString(){return "Minecraft game session (redacted)";}
 }
 interface Source {Session current()throws Failure;}
 interface Transport {JsonObject profile(Session session)throws Failure;JsonObject upload(Session session,byte[] png,boolean slim)throws Failure;}
 static final Source GAME=new Source(){public Session current()throws Failure{return capture(RuntimeHooks.client);}};
 static final Transport OFFICIAL=new Official();
 static Session capture(Object client)throws Failure{
  Object user=RuntimeHooks.callQuiet(client,new String[]{"getSession","getUser","method_1548"});
  Object token=RuntimeHooks.callQuiet(user,new String[]{"getAccessToken","method_1674"});Object id=RuntimeHooks.callQuiet(user,new String[]{"getUuidOrNull","getProfileId","getUuid","method_44717"});
  try{return new Session(token instanceof String?(String)token:null,id instanceof UUID?(UUID)id:UUID.fromString(String.valueOf(id)));}catch(RuntimeException invalid){throw new Failure(Code.SESSION);}
 }
 static void apply(Source source,SkinImage image,boolean slim,Transport transport)throws Failure{
  if(image==null||slim&&image.legacy)throw new Failure(Code.REJECTED);
  Session session=source.current();identity(transport.profile(session),session);
  if(!session.same(source.current()))throw new Failure(Code.CANCELLED);
  JsonObject reply=transport.upload(session,image.png(),slim);
  if(reply==null)reply=transport.profile(session);
  identity(reply,session);
  try{for(JsonElement element:reply.getAsJsonArray("skins")){JsonObject skin=element.getAsJsonObject();if("ACTIVE".equalsIgnoreCase(skin.get("state").getAsString())&&(slim?"SLIM":"CLASSIC").equalsIgnoreCase(skin.get("variant").getAsString()))return;}}catch(RuntimeException invalid){}
  throw new Failure(Code.CONFIRMATION);
 }
 private static void identity(JsonObject json,Session session)throws Failure{
  try{if(json!=null&&json.get("id").getAsString().replace("-","").equalsIgnoreCase(session.id.toString().replace("-","")))return;}catch(RuntimeException invalid){}throw new Failure(Code.OWNERSHIP);
 }
 interface Connections {javax.net.ssl.HttpsURLConnection open(URL url)throws IOException;}
 static final class Official implements Transport {
  private final Connections connections;
  private static final java.util.Timer DEADLINES=new java.util.Timer("centuria-skin-http-deadlines",true);
  Official(){this(new Connections(){public javax.net.ssl.HttpsURLConnection open(URL url)throws IOException{return (javax.net.ssl.HttpsURLConnection)url.openConnection();}});}
  Official(Connections connections){this.connections=connections;}
  private static final String PROFILE="https://api.minecraftservices.com/minecraft/profile";
  public JsonObject profile(Session s)throws Failure{return send(s,false,null,null);}
  public JsonObject upload(Session s,byte[] png,boolean slim)throws Failure{
   String boundary="centuria-"+UUID.randomUUID().toString();
   try{ByteArrayOutputStream body=new ByteArrayOutputStream();body.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n"+(slim?"slim":"classic")+"\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));body.write(png);body.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));return send(s,true,body.toByteArray(),boundary);}catch(IOException impossible){if(impossible instanceof Failure)throw (Failure)impossible;throw new Failure(Code.REJECTED);}
  }
  private JsonObject send(Session s,boolean post,byte[] body,String boundary)throws Failure{
   javax.net.ssl.HttpsURLConnection request=null;java.util.TimerTask deadline=null;
   try{
    request=connections.open(new URL(PROFILE+(post?"/skins":"")));
    final javax.net.ssl.HttpsURLConnection timed=request;deadline=new java.util.TimerTask(){public void run(){timed.disconnect();}};DEADLINES.schedule(deadline,25000);
    java.net.HttpURLConnection c=request;c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestMethod(post?"POST":"GET");c.setRequestProperty("Authorization","Bearer "+s.token);c.setRequestProperty("User-Agent","CenturiaClient/SkinStudio");c.setRequestProperty("Accept","application/json");
    if(post){c.setDoOutput(true);c.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);c.setFixedLengthStreamingMode(body.length);try(OutputStream out=c.getOutputStream()){out.write(body);}}
    int code=c.getResponseCode();if(code==401)throw new Failure(Code.SESSION);if(code==403||code==404)throw new Failure(Code.OWNERSHIP);if(code==429)throw new Failure(Code.RATE_LIMIT);if(code==400)throw new Failure(Code.REJECTED);if(code<200||code>=300)throw new Failure(post?Code.CONFIRMATION:Code.NETWORK);
    byte[] bytes;try(InputStream in=c.getInputStream()){bytes=SkinImage.bounded(in,131072);}if(bytes.length==0&&post)return null;
    try{return new JsonParser().parse(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();}catch(RuntimeException invalid){throw new Failure(Code.CONFIRMATION);}
   }catch(Failure known){throw known;}catch(Exception unavailable){throw new Failure(post?Code.CONFIRMATION:Code.NETWORK);}finally{if(deadline!=null)deadline.cancel();DEADLINES.purge();if(request!=null)request.disconnect();}
  }
 }
}
