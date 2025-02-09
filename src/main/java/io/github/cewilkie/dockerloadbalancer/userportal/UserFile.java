package io.github.cewilkie.dockerloadbalancer.userportal;

public class UserFile {
    private final String name;
    private final int isRemote;
    private int ownerID;
    private String ownerName;
    private int creatorID;
    private String creatorName = "You";

    private final AccessLevel accessLevel;
    public enum AccessLevel {
        HIDDEN, READONLY, WRITEONLY, READWRITE
    }

    public UserFile(String _name, int _remote, AccessLevel _accessLevel) {
        name = _name;
        isRemote = _remote;
        accessLevel = _accessLevel;
    }

    public void setCreator(int _creatorID, String _originalOwner) {
        creatorID = _creatorID;
        creatorName = _originalOwner;
    }

    public void setOwner(int _ownerID, String _ownerName) {
        ownerID = _ownerID;
        ownerName = _ownerName;
    }

    public String getName() { return name; }
    public String getLocal() { return (isRemote == 0 ? "Only Local" : (isRemote == 1 ? "Only Remote" : "Local & Remote") ); }
    public String getAccessLevel() { return accessLevel.toString(); }
    public String getCreatorName() { return creatorName; }
    public int getCreatorID() { return creatorID; }
    public String getOwnerName() { return ownerName; }
    public int getOwnerID() { return ownerID; }
}
