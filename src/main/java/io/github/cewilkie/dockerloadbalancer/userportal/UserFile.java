package io.github.cewilkie.dockerloadbalancer.userportal;

public class UserFile {
    private String name;
    private boolean isLocal;
    private AccessLevel accessLevel;
    public enum AccessLevel {
        HIDDEN, READONLY, WRITEONLY, READWRITE
    }

    public UserFile(String _name, boolean _local, AccessLevel _accessLevel) {
        name = _name;
        isLocal = _local;
        accessLevel = _accessLevel;
    }

    public String getName() { return name; }
    public String getLocal() { return (isLocal ? "Yes" : "No"); }
    public String getAccessLevel() { return accessLevel.toString(); }
}
