package dev.freebuff.launcher.auth;

interface SecureTokenStore {
    byte[] read(String id)throws AuthException;
    void write(String id,byte[] cleartext)throws AuthException;
    void delete(String id)throws AuthException;
}
