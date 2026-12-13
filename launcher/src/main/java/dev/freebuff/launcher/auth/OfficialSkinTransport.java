package dev.freebuff.launcher.auth;
import com.google.gson.*;import java.io.*;import java.net.*;import java.net.http.*;import java.nio.charset.StandardCharsets;import java.time.Duration;
/** Only official profile/skin endpoints receive a bearer token. Texture downloads are anonymous. */
final class OfficialSkinTransport implements SkinTransport {
 private static final URI PROFILE=URI.create("https://api.minecraftservices.com/minecraft/profile"),UPLOAD=URI.create(PROFILE+"/skins"),RESET=URI.create(UPLOAD+"/active");
 private static final class Client {static final HttpClient HTTP=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(10)).build();}
 private final MicrosoftAuthService auth;private final java.util.function.Supplier<HttpClient> http;private final long deadlineMs;
 OfficialSkinTransport(MicrosoftAuthService auth){this.auth=auth;this.http=()->Client.HTTP;this.deadlineMs=20_000;}
 OfficialSkinTransport(MicrosoftAuthService auth,HttpClient http){this(auth,http,20_000);}
 OfficialSkinTransport(MicrosoftAuthService auth,HttpClient http,long deadlineMs){if(deadlineMs<1||deadlineMs>20_000)throw new IllegalArgumentException();this.auth=auth;this.http=()->http;this.deadlineMs=deadlineMs;}
 static void validate(URI uri,String method,boolean authenticated)throws SkinException{
  boolean safe=authenticated?((uri.equals(PROFILE)&&method.equals("GET"))||(uri.equals(UPLOAD)&&method.equals("POST"))||(uri.equals(RESET)&&method.equals("DELETE"))):method.equals("GET")&&(isPublicProfile(uri)||uri.equals(textureUri(uri.toString())));
  if(!safe)throw new SkinException(SkinException.Code.TEXTURE);
 }
 static URI publicProfileUri(String uuid)throws SkinException{String id=uuid==null?"":uuid.replace("-","");if(!id.matches("[a-fA-F0-9]{32}"))throw new SkinException(SkinException.Code.PROFILE);return URI.create("https://sessionserver.mojang.com/session/minecraft/profile/"+id.toLowerCase(java.util.Locale.ROOT));}
 private static boolean isPublicProfile(URI uri){return "https".equals(uri.getScheme())&&"sessionserver.mojang.com".equals(uri.getHost())&&uri.getUserInfo()==null&&uri.getPort()==-1&&uri.getRawQuery()==null&&uri.getFragment()==null&&uri.getRawPath().matches("/session/minecraft/profile/[a-f0-9]{32}");}
 public JsonObject publicProfile(String uuid)throws IOException{
  JsonObject raw=json(send(publicProfileUri(uuid),"GET",null,null,null,65536));JsonObject converted=new JsonObject();converted.add("id",raw.get("id"));JsonArray skins=new JsonArray();
  try{for(JsonElement property:raw.getAsJsonArray("properties")){JsonObject p=property.getAsJsonObject();if(!"textures".equals(p.get("name").getAsString()))continue;byte[] bytes=java.util.Base64.getDecoder().decode(p.get("value").getAsString());if(bytes.length>32768)throw new IOException();JsonObject data=json(bytes);if(data.has("profileId")&&!uuid.replace("-","").equalsIgnoreCase(data.get("profileId").getAsString()))throw new IOException();JsonObject textures=data.getAsJsonObject("textures");if(textures!=null&&textures.has("SKIN")){JsonObject skin=textures.getAsJsonObject("SKIN"),item=new JsonObject();item.addProperty("state","ACTIVE");item.addProperty("url",textureUri(skin.get("url").getAsString()).toString());item.addProperty("variant",skin.has("metadata")&&skin.getAsJsonObject("metadata").has("model")&&skin.getAsJsonObject("metadata").get("model").getAsString().equals("slim")?"SLIM":"CLASSIC");skins.add(item);}break;}}catch(Exception malformed){throw new SkinException(SkinException.Code.PROFILE);}converted.add("skins",skins);return converted;
 }
 static URI textureUri(String url)throws SkinException{try{URI uri=URI.create(url);if(!("https".equals(uri.getScheme())||"http".equals(uri.getScheme()))||!"textures.minecraft.net".equals(uri.getHost())||uri.getUserInfo()!=null||uri.getPort()!=-1||uri.getRawQuery()!=null||uri.getFragment()!=null||!uri.getRawPath().matches("/texture/[a-fA-F0-9]{32,128}"))throw new IllegalArgumentException();return URI.create("https://textures.minecraft.net"+uri.getRawPath());}catch(Exception ex){throw new SkinException(SkinException.Code.TEXTURE);}}
 private byte[] send(URI uri,String method,MicrosoftAuthService.ValidatedSession session,byte[] body,String contentType,int limit)throws IOException{
  validate(uri,method,session!=null);HttpRequest request;
  try{var builder=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).header("User-Agent","CenturiaLauncher/1.0").header("Accept",session==null&&!isPublicProfile(uri)?"image/png":"application/json");if(contentType!=null)builder.header("Content-Type",contentType);builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofByteArray(body));request=session==null?builder.build():auth.withLaunchPermission(session,()->builder.header("Authorization","Bearer "+session.accessToken()).build());}
  catch(AuthException ex){throw ex;}catch(Exception ex){throw new SkinException(SkinException.Code.NETWORK);}
  var pending=http.get().sendAsync(request,info->new BoundedBody(limit));
  try{var response=pending.get(deadlineMs,java.util.concurrent.TimeUnit.MILLISECONDS);
   int status=response.statusCode();if(status==401)throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);if(status==403)throw new SkinException(SkinException.Code.FORBIDDEN);if(status==429)throw new SkinException(SkinException.Code.RATE_LIMITED);if(status/100!=2)throw new SkinException(SkinException.Code.SERVICE);
   return response.body();
  }catch(AuthException|SkinException ex){throw ex;}catch(InterruptedException ex){pending.cancel(true);Thread.currentThread().interrupt();throw new SkinException(SkinException.Code.NETWORK);}catch(Exception ex){pending.cancel(true);throw new SkinException(SkinException.Code.NETWORK);}
 }
 static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
  private final int limit;private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();private final java.util.concurrent.CompletableFuture<byte[]> result=new java.util.concurrent.CompletableFuture<>();private java.util.concurrent.Flow.Subscription subscription;
  BoundedBody(int limit){this.limit=limit;}
  public java.util.concurrent.CompletionStage<byte[]> getBody(){return result;}
  public void onSubscribe(java.util.concurrent.Flow.Subscription s){subscription=s;s.request(1);}
  public void onNext(java.util.List<java.nio.ByteBuffer> chunks){for(var chunk:chunks){if(chunk.remaining()>limit-bytes.size()){subscription.cancel();result.completeExceptionally(new IOException("Skin response too large"));return;}byte[] part=new byte[chunk.remaining()];chunk.get(part);bytes.writeBytes(part);}subscription.request(1);}
  public void onError(Throwable error){result.completeExceptionally(new IOException("Skin response unavailable"));}
  public void onComplete(){result.complete(bytes.toByteArray());}
 }
 private static JsonObject json(byte[] bytes)throws SkinException{try{return JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();}catch(Exception ex){throw new SkinException(SkinException.Code.PROFILE);}}
 public JsonObject profile(MicrosoftAuthService.ValidatedSession session)throws IOException{return json(send(PROFILE,"GET",session,null,null,131072));}
 public JsonObject upload(MicrosoftAuthService.ValidatedSession session,byte[] png,String variant)throws IOException{
  if(!variant.equals("classic")&&!variant.equals("slim"))throw new SkinException(SkinException.Code.IMAGE);
  String boundary="centuria-"+java.util.UUID.randomUUID();var body=new ByteArrayOutputStream();try{body.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n"+variant+"\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));body.write(png);body.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));}catch(IOException ex){throw new SkinException(SkinException.Code.IMAGE);}
  byte[] result=send(UPLOAD,"POST",session,body.toByteArray(),"multipart/form-data; boundary="+boundary,131072);try{return result.length==0?profile(session):json(result);}catch(IOException ex){throw new SkinException(SkinException.Code.CONFIRMATION);}
 }
 public void reset(MicrosoftAuthService.ValidatedSession session)throws IOException{send(RESET,"DELETE",session,null,null,131072);}
 public byte[] texture(URI uri)throws IOException{return send(uri,"GET",null,null,null,SkinFile.LIMIT);}
}
