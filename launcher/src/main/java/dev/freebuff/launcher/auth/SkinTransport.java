package dev.freebuff.launcher.auth;
import com.google.gson.JsonObject;import java.io.IOException;import java.net.URI;
/** Injectable boundary. Test/custom auth backends have no skin-network capability by default. */
interface SkinTransport {
 default JsonObject publicProfile(String uuid)throws IOException{throw new SkinException(SkinException.Code.SERVICE);}
 JsonObject profile(MicrosoftAuthService.ValidatedSession session)throws IOException;
 JsonObject upload(MicrosoftAuthService.ValidatedSession session,byte[] png,String variant)throws IOException;
 void reset(MicrosoftAuthService.ValidatedSession session)throws IOException;
 byte[] texture(URI uri)throws IOException;
 static SkinTransport unavailable(){return new SkinTransport(){private SkinException denied(){return new SkinException(SkinException.Code.SERVICE);}public JsonObject profile(MicrosoftAuthService.ValidatedSession s)throws IOException{throw denied();}public JsonObject upload(MicrosoftAuthService.ValidatedSession s,byte[] p,String v)throws IOException{throw denied();}public void reset(MicrosoftAuthService.ValidatedSession s)throws IOException{throw denied();}public byte[] texture(URI u)throws IOException{throw denied();}};}
}
