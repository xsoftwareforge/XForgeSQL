package de.syranda.spidermysql.builder;

/**
 * Represents a SQL JOIN clause between two tables. This class encapsulates all the necessary details
 * needed to construct a JOIN clause, such as the names of the tables, the type of join, and the condition
 * on which the join is based. It allows building a JOIN clause string that can be integrated into larger SQL queries.
 *
 * @author Xearox
 * @version 1.13.0
 * @since 1.13.0
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class Join {
    private String table1;            // The name of the first table in the join.
    private String table2;            // The name of the second table in the join.
    private JoinType joinType;        // The type of the join (e.g., INNER, LEFT, RIGHT, FULL, CROSS).
    private JoinCondition joinCondition; // The condition on which the join is based.

    /**
     * Constructs a Join object with specified details for the join operation.
     *
     * @param table1 The name of the first table involved in the join.
     * @param table2 The name of the second table involved in the join.
     * @param joinType The type of join to be performed.
     * @param joinCondition The condition defining how the join matches rows between the two tables.
     */
    public Join(String table1, String table2, JoinType joinType, JoinCondition joinCondition) {
        this.table1 = table1;
        this.table2 = table2;
        this.joinType = joinType;
        this.joinCondition = joinCondition;
    }

    /**
     * Gets the name of the first table involved in the join.
     *
     * @return A string representing the name of the first table.
     */
    public String getTable1() {
        return table1;
    }

    /**
     * Sets the name of the first table involved in the join.
     *
     * @param table1 The name of the first table.
     */
    public void setTable1(String table1) {
        this.table1 = table1;
    }

    /**
     * Gets the name of the second table involved in the join.
     *
     * @return A string representing the name of the second table.
     */
    public String getTable2() {
        return table2;
    }

    /**
     * Sets the name of the second table involved in the join.
     *
     * @param table2 The name of the second table.
     */
    public void setTable2(String table2) {
        this.table2 = table2;
    }

    /**
     * Gets the type of the join.
     *
     * @return The JoinType enum indicating the type of the join.
     */
    public JoinType getJoinType() {
        return joinType;
    }

    /**
     * Sets the type of the join.
     *
     * @param joinType The JoinType enum value indicating the type of the join.
     */
    public void setJoinType(JoinType joinType) {
        this.joinType = joinType;
    }

    /**
     * Gets the condition on which the join is based.
     *
     * @return The JoinCondition object encapsulating the condition of the join.
     */
    public JoinCondition getJoinCondition() {
        return joinCondition;
    }

    /**
     * Sets the condition on which the join is based.
     *
     * @param joinCondition The JoinCondition object defining how the join matches rows.
     */
    public void setJoinCondition(JoinCondition joinCondition) {
        this.joinCondition = joinCondition;
    }
    
    /**
     * Generates the SQL string representing this join clause. The format of the string depends
     * on the type of join and includes the necessary ON clause if applicable, except for CROSS joins,
     * which do not require a condition.
     *
     * @return A string representing the SQL join clause.
     */
    public String getJoin() {
        if (this.joinType == JoinType.CROSS) {
            return String.format("%s %s %s", this.table1, joinType.getSql(), this.table2);
        } else {
            return String.format("%s %s %s ON %s", this.table1, joinType.getSql(), this.table2, this.joinCondition.toString());
        }
    }
}
