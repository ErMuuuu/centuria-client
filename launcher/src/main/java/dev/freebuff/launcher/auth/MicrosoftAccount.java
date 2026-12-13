package dev.freebuff.launcher.auth;

import java.util.UUID;

/** Public profile metadata only. No credentials are serialized with accounts. */
public final class MicrosoftAccount implements Account {
    public final String username;
    public final String uuid;
    public MicrosoftAccount(String username,String uuid) {
        if(!AccountValidator.isValid(username))throw new IllegalArgumentException("Invalid Minecraft profile name");
        this.username=username;this.uuid=UUID.fromString(uuid).toString();
    }
    @Override public String username(){return username;}
    @Override public String uuid(){return uuid;}
    @Override public String accessToken(){throw new IllegalStateException("Profile metadata does not contain tokens");}
    @Override public String skinPathOrUrl(){return "";}
    @Override public String toString(){return username;}
    @Override public boolean equals(Object other){return other instanceof MicrosoftAccount a&&uuid.equals(a.uuid);}
    @Override public int hashCode(){return uuid.hashCode();}
}
