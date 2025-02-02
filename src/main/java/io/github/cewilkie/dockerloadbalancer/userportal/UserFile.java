package io.github.cewilkie.dockerloadbalancer.userportal;

public class UserFile {
    private String name;
    private boolean isLocal;
    private int ownerID;
    private String ownerName;
    private String creatorName = "You";

    private AccessLevel accessLevel;
    public enum AccessLevel {
        HIDDEN, READONLY, WRITEONLY, READWRITE
    }

    public UserFile(String _name, boolean _local, AccessLevel _accessLevel) {
        name = _name;
        isLocal = _local;
        accessLevel = _accessLevel;
    }

    public void setCreator(String _originalOwner) {
        creatorName = _originalOwner;
    }

    public void setOwner(int _ownerID, String _ownerName) {
        ownerID = _ownerID;
        ownerName = _ownerName;
    }

    public String getName() { return name; }
    public String getLocal() { return (isLocal ? "Yes" : "No"); }
    public String getAccessLevel() { return accessLevel.toString(); }
    public String getCreatorName() { return creatorName; }
    public String getOwnerName() { return ownerName; }
}
