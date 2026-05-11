// this is a simple class to define the protocol commands and responses used by the client and server applications.
//this file not neccesarily need to be project but it is used to avoid hardcoding strings in multiple places and to keep the code organized.
// all of this optional but it is good practice to have a central place for protocol definitions in networked applications. 
public class Protocol {
    public static final String CMD_GET_FILE = "GETFILE";
    public static final String CMD_OVERVIEW = "OVERVIEW";
    public static final String CMD_VERIFY = "VERIFY";
    public static final String CMD_QUIT = "QUIT";

    public static final String RESP_FILES = "FILES";
    public static final String RESP_FILEDATA = "FILEDATA";
    public static final String RESP_OVERVIEW = "OVERVIEW";
    public static final String RESP_VERIFYHASH = "VERIFYHASH";
    public static final String RESP_ERROR = "ERROR";
    public static final String RESP_END = "END";
}
