package core;

public class Dataset {
    private final double[][] data; // data[row][col]
    private final String[] attributeNames;

    public Dataset(double[][] data, String[] attributeNames) {
        this.data = data;
        this.attributeNames = attributeNames;
    }

    public int getNumRows() { return data.length; }
    public int getNumCols() { return attributeNames.length; }
    public double getValue(int row, int col) { return data[row][col]; }
    public String getAttributeName(int col) { return attributeNames[col]; }
}
