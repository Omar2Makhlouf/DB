package DBMS;

import java.io.Serializable;
import java.util.HashMap;

public class BitmapIndex implements Serializable {
    
    private String columnName;
    private HashMap<String, StringBuilder> index; 
    private int recordCount;
    
    public BitmapIndex(String columnName) {
        this.columnName = columnName;
        this.index = new HashMap<>();
        this.recordCount = 0;
    }
    public void addRecord(String value){
    	for (String key : index.keySet()) {
    		if (!key.equalsIgnoreCase(value))
    			index.get(key).append("0");
        }
        if (!index.containsKey(value)) {
            StringBuilder bits = new StringBuilder();
            for (int i = 0; i < recordCount; i++) {
                bits.append("0");
            }
            index.put(value, bits);
        }
        index.get(value).append("1");
        recordCount++;
    }
    public String getBits(String value) {
    	StringBuilder r=new StringBuilder();
    	if (index.containsKey(value)){
    		return index.get(value).toString();
    	}
    	for (int i=0;i<recordCount;i++)
    		r.append("0");
    	return r.toString();
	}
    
    
}