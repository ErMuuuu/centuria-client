package dev.freebuff.launcher.auth;

import java.util.*;

/** Secure persistence when available; otherwise verified sessions live only in this process. */
final class SessionTokenStore implements SecureTokenStore {
    private final SecureTokenStore persistent;
    private final Map<String,byte[]> memory=new HashMap<>();
    private final Set<String> temporary=new HashSet<>();
    SessionTokenStore(SecureTokenStore persistent){this.persistent=persistent;}
    private static boolean unavailable(AuthException ex){return ex.code()==AuthException.Code.STORAGE||ex.code()==AuthException.Code.UNSUPPORTED_OS;}
    synchronized boolean temporary(String id){return temporary.contains(id);}
    @Override public synchronized byte[] read(String id)throws AuthException{
        byte[] current=memory.get(id);if(current!=null)return current.clone();
        try{byte[] saved=persistent.read(id);if(saved!=null)remember(id,saved);return saved;}
        catch(AuthException ex){if(unavailable(ex))throw new AuthException(AuthException.Code.SESSION_SIGN_IN_REQUIRED);throw ex;}
    }
    @Override public synchronized void write(String id,byte[] value)throws AuthException{
        if(Thread.currentThread().isInterrupted())throw new AuthException(AuthException.Code.CANCELLED);
        boolean sessionOnly=temporary.contains(id);
        if(!sessionOnly)try{persistent.write(id,value);}catch(AuthException ex){if(Thread.currentThread().isInterrupted())throw new AuthException(AuthException.Code.CANCELLED);if(!unavailable(ex))throw ex;sessionOnly=true;}
        if(Thread.currentThread().isInterrupted())throw new AuthException(AuthException.Code.CANCELLED);
        remember(id,value);if(sessionOnly)temporary.add(id);else temporary.remove(id);
    }
    private void remember(String id,byte[] value){byte[] previous=memory.put(id,value.clone());if(previous!=null)Arrays.fill(previous,(byte)0);}
    private void clear(String id){byte[] value=memory.remove(id);if(value!=null)Arrays.fill(value,(byte)0);temporary.remove(id);}
    /** Forget remains strict: do not claim inaccessible persistent credentials were erased. */
    @Override public synchronized void delete(String id)throws AuthException{try{persistent.delete(id);}finally{clear(id);}}
    synchronized void endSession(String id)throws AuthException{
        boolean sessionOnly=temporary.contains(id);
        try{persistent.delete(id);}catch(AuthException ex){if(!sessionOnly||!unavailable(ex))throw ex;}finally{clear(id);}
    }
}
