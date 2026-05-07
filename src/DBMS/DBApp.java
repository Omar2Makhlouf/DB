package DBMS;

import java.io.IOException;
import java.util.*;

public class DBApp
{
	static int dataPageSize = 2;


	public static void createTable(String tableName, String[] columnsNames)
	{
		Table t = new Table(tableName, columnsNames);
		FileManager.storeTable(tableName, t);
	}

	public static void insert(String tableName, String[] record)
	{
		Table t = FileManager.loadTable(tableName);
		t.insert(record);
		FileManager.storeTable(tableName, t);
		if (t.getIndexedCols().size()>0){
			for (String col : t.getIndexedCols()){
				BitmapIndex b =FileManager.loadTableIndex(tableName, col);
				b.addRecord(record[t.getColIndex(col)]);
				FileManager.storeTableIndex(tableName, col, b);
			}
		}
	}

	public static ArrayList<String []> select(String tableName)
	{
		Table t = FileManager.loadTable(tableName);
		ArrayList<String []> res = t.select();
		FileManager.storeTable(tableName, t);
		return res;
	}

	public static ArrayList<String []> select(String tableName, int pageNumber, int recordNumber)
	{
		Table t = FileManager.loadTable(tableName);
		ArrayList<String []> res = t.select(pageNumber, recordNumber);
		FileManager.storeTable(tableName, t);
		return res;
	}

	public static ArrayList<String []> select(String tableName, String[] cols, String[] vals)
	{
		Table t = FileManager.loadTable(tableName);
		ArrayList<String []> res = t.select(cols, vals);
		FileManager.storeTable(tableName, t);
		return res;
	}

	public static String getFullTrace(String tableName)
	{
		Table t = FileManager.loadTable(tableName);
		String res = t.getFullTrace();
		return res;
	}

	public static String getLastTrace(String tableName)
	{
		Table t = FileManager.loadTable(tableName);
		String res = t.getLastTrace();
		return res;
	}
	
	public static ArrayList<String []> validateRecords(String tableName){
		Table t=FileManager.loadTable(tableName);
		ArrayList<Integer> pageN=new ArrayList<Integer>();
		ArrayList<String[]> pages = new ArrayList<String[]>();
		for (int i=0;i<t.getPageCount();i++){
			Page p = FileManager.loadTablePage(tableName, i);
			if (p==null){
				pageN.add(i);
			}
		}
		for (int n : pageN){
			ArrayList<String[]>pageR=t.getRecordsFromTrace(n);
			pages.addAll(pageR);
		}
		String trace="Validating records: " + pages.size() + " records missing.";
		t.addTrace(trace);
		FileManager.storeTable(tableName, t);
		
		return pages;
	}
	
	public static void recoverRecords(String tableName, ArrayList<String[]> missing){
		Table t =FileManager.loadTable(tableName);
		ArrayList<Integer> pages =new ArrayList<Integer>();
		for(int i=0;i<t.getPageCount();i++){
			Page p=FileManager.loadTablePage(tableName, i);
			if (p==null)
				pages.add(i);
		}
		for (int n:pages){
			Page p=new Page();
			for (String[] record: missing){
				if(n==t.getRecordNum(record))
					p.insert(record);
			}
			FileManager.storeTablePage(tableName, n, p);
		}
	    t.addTrace("Recovering " + missing.size() + " records in pages: " + pages + ".");
	    FileManager.storeTable(tableName, t);

	}
	
	public static void createBitMapIndex(String tableName, String colName){
		long start=System.currentTimeMillis();
		BitmapIndex b=new BitmapIndex(colName);
		Table t= FileManager.loadTable(tableName);
		for (int i=0;i<t.getPageCount();i++){
			Page p= FileManager.loadTablePage(tableName, i);
			for(int j=0;j<p.getRecords().size();j++){
				String[] a=p.getRecords().get(j);
				String s=a[t.getColIndex(colName)];
				b.addRecord(s);
			}
		}
		FileManager.storeTableIndex(tableName, colName, b);
		long stop = System.currentTimeMillis();
		t.addTrace("Index created for column: "+colName+", execution time (mil):"+(stop-start));
		t.addIndexedCol(colName);
		FileManager.storeTable(tableName, t);
	}
	
	public static String getValueBits(String tableName, String colName, String value){
		BitmapIndex b=FileManager.loadTableIndex(tableName, colName);
		return b.getBits(value);
	}
	
	public static ArrayList<String []> selectIndex(String tableName, String[] cols, String[] vals){
		long start=System.currentTimeMillis();
		Table t=FileManager.loadTable(tableName);
		ArrayList<String[]> res=new ArrayList<String[]>();
		int indexed=0;
		String r= ones(tableName);
		ArrayList<String> indexedCols = new ArrayList<String>();
	    ArrayList<String> nonIndexedCols = new ArrayList<String>();
	    ArrayList<String> nonIndexedVals = new ArrayList<String>();
	    String trace="";
		for(int j=0;j<cols.length;j++){
			boolean found = false;
			for (String c : t.getIndexedCols()){
				if (c.equalsIgnoreCase(cols[j])){
					indexed++;
					indexedCols.add(cols[j]);
					found = true;
					break;
				}
			}
			if(!found){
				nonIndexedCols.add(cols[j]);
				nonIndexedVals.add(vals[j]);
			}
		}
		if (indexed>0){
			for (int i=0;i<cols.length;i++){
				if(t.getIndexedCols().contains(cols[i])){
				String b=getValueBits(tableName, cols[i], vals[i]);
				r=anding (b,r);
				}
			}
			ArrayList<String[]> indexR=getRecordsFromBits(tableName, t, r);
			if (nonIndexedCols.size()==0){
				res=indexR;
				ArrayList<String> sortedIndexedCols = new ArrayList<>(indexedCols);
				Collections.sort(sortedIndexedCols);	
				trace="Select index condition:" + Arrays.toString(cols) + "->" + Arrays.toString(vals)
				        + ", Indexed columns: " + sortedIndexedCols
				        + ", Indexed selection count: " + indexR.size()
				        + ", Final count: " + res.size()
				        + ", execution time (mil):" ;
			}
			else{
	            String[] nonIndxColsA = nonIndexedCols.toArray(new String[0]);
	            String[] nonIndxVA = nonIndexedVals.toArray(new String[0]);
	            for (String[] record : indexR) {
	                if (matchesCondition(record, t, nonIndxColsA, nonIndxVA)) {
	                	res.add(record);
	                }
	            }
	            ArrayList<String> sortedIndexedCols = new ArrayList<>(indexedCols);
				Collections.sort(sortedIndexedCols);
	            ArrayList<String> sortedNonIndexedCols = new ArrayList<>(nonIndexedCols);
				Collections.sort(sortedNonIndexedCols);
	            trace="Select index condition:" + Arrays.toString(cols) + "->" + Arrays.toString(vals)
				        + ", Indexed columns: " + sortedIndexedCols+", Indexed selection count: " + indexR.size()+
				        ", Non Indexed: " +  sortedNonIndexedCols +", Final count: "+ res.size()+", execution time (mil):" ;
			}
		}
		else {
		    res = select(tableName, cols, vals);
		    t.removeLastTrace();
		    String[] sortedCols = cols.clone();
		    Arrays.sort(sortedCols);
		    trace = "Select index condition:" + Arrays.toString(cols) + "->" + Arrays.toString(vals)
		            + ", Non Indexed: " + Arrays.toString(sortedCols)
		            + ", Final count: " + res.size()
		            + ", execution time (mil):";
		}
		long stop=System.currentTimeMillis();
		trace+= (stop - start);
		t.addTrace(trace);
		FileManager.storeTable(tableName, t);
		return res;
	}

	public static String anding(String s1,String s2){
		String r="";
		StringBuilder b1=new StringBuilder(s1);
		StringBuilder b2=new StringBuilder(s2);
		for(int i=0;i<b1.length();i++){
			if (b1.charAt(i)==b2.charAt(i)&&b1.charAt(i)=='1'){
				r+="1";
			}else r+="0";
		}
		return r;
	}
	
	public static String ones (String table){
		Table t=FileManager.loadTable(table);
		String r="";
		for (int i=0;i<t.getRecordsCount();i++){
			r+="1";
		}
		return r;
	}
	
	public static ArrayList<String[]> getRecordsFromBits(String tableName, Table t, String bits) {
	    ArrayList<String[]> res = new ArrayList<String[]>();
	    int recordIndex = 0;
	    for (int i = 0; i < t.getPageCount(); i++) {
	        Page p = FileManager.loadTablePage(tableName, i);
	        for (int j = 0; j < p.getRecords().size(); j++) {
	            if (bits.charAt(recordIndex) == '1') {
	                res.add(p.getRecords().get(j));
	            }
	            recordIndex++;
	        }
	    }
	    return res;
	}
	
	public static boolean matchesCondition(String[] record, Table t, String[] cols, String[] vals) {
	    for (int i = 0; i < cols.length; i++) {
	        int colIndex = t.getColIndex(cols[i]);
	        if (!record[colIndex].equalsIgnoreCase(vals[i])) {
	            return false;
	        }
	    }
	    return true;
	}
	
	public static void main(String []args) throws IOException
	{
		FileManager.reset();
		/*
		String[] cols = {"id","name","major","semester","gpa"};
		createTable("student", cols);
		String[] r1 = {"1", "stud1", "CS", "5", "0.9"};
		insert("student", r1);
		String[] r2 = {"2", "stud2", "BI", "7", "1.2"};
		insert("student", r2);
		String[] r3 = {"3", "stud3", "CS", "2", "2.4"};
		insert("student", r3);
		String[] r4 = {"4", "stud4", "DMET", "9", "1.2"};
		insert("student", r4);
		String[] r5 = {"5", "stud5", "BI", "4", "3.5"};
		insert("student", r5);
		 System.out.println("Output of selecting the whole table content:");
		ArrayList<String[]> result1 = select("student");
		 for (String[] array : result1) {
		 for (String str : array) {
		 System.out.print(str + " ");
		 }
		 System.out.println();
		 }
		 
		 System.out.println("--------------------------------");
		 System.out.println("Output of selecting the output by position:");
		ArrayList<String[]> result2 = select("student", 1, 1);
		 for (String[] array : result2) {
		 for (String str : array) {
		 System.out.print(str + " ");
		 }
		 System.out.println(); 
		 }
		 
		 System.out.println("--------------------------------");
		 System.out.println("Output of selecting the output by column condition:");
		ArrayList<String[]> result3 = select("student", new String[]{"gpa"}, new
		String[]{"1.2"});
		 for (String[] array : result3) {
		 for (String str : array) {
		 System.out.print(str + " ");
		 }
		 System.out.println(); 
		 }
		 System.out.println("--------------------------------");
		System.out.println("Full Trace of the table:");
		System.out.println(getFullTrace("student"));
		System.out.println("--------------------------------");
		System.out.println("Last Trace of the table:");
		System.out.println(getLastTrace("student"));
		System.out.println("--------------------------------");
		System.out.println("The trace of the Tables Folder:");
		System.out.println(FileManager.trace());
		FileManager.reset();
		System.out.println("--------------------------------");
		System.out.println("The trace of the Tables Folder after resetting:");
		System.out.println(FileManager.trace());
		*/
	}

}
