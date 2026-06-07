package de.syranda.spidermysql.builder;

/**
 * Represents a condition used in a SQL JOIN operation. This class encapsulates the column names
 * from both tables that are used to perform the join.
 *
 * @author Xearox
 * @version 1.13.0
 * @since 1.13.0
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class JoinCondition {
    private String leftColumn;  // The column name from the left table.
    private String rightColumn; // The column name from the right table.

    /**
     * Constructs a JoinCondition with specified column names for the join operation.
     *
     * @param leftColumn The column name from the left table used in the join condition.
     * @param rightColumn The column name from the right table used in the join condition.
     */
    public JoinCondition(String leftColumn, String rightColumn) {
        this.leftColumn = leftColumn;
        this.rightColumn = rightColumn;
    }

    /**
     * Gets the column name from the left table used in the join condition.
     *
     * @return A string representing the left column name.
     */
    public String getLeftColumn() {
        return leftColumn;
    }

    /**
     * Sets the column name from the left table used in the join condition.
     *
     * @param leftColumn The new left column name.
     */
    public void setLeftColumn(String leftColumn) {
        this.leftColumn = leftColumn;
    }

    /**
     * Gets the column name from the right table used in the join condition.
     *
     * @return A string representing the right column name.
     */
    public String getRightColumn() {
        return rightColumn;
    }

    /**
     * Sets the column name from the right table used in the join condition.
     *
     * @param rightColumn The new right column name.
     */
    public void setRightColumn(String rightColumn) {
        this.rightColumn = rightColumn;
    }

    /**
     * Returns a string representation of the join condition, formatted as 'leftColumn = rightColumn'.
     *
     * @return A string representing the SQL join condition.
     */
    @Override
    public String toString() {
        return leftColumn + " = " + rightColumn;
    }
}
