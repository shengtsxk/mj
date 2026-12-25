package inkrealm.core.mods;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;

public class ModInfo {
    public String id, name, version, author, description, entry;
    public String fileName;
    public FileHandle file;
    public boolean enabled;
    public boolean classLoaded;
    public String runtimeNote = "";
    public final Array<String> blockKeys = new Array<String>();
    public final Array<String> blockNames = new Array<String>();
    public int populateCount = 0;
}
