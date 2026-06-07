package com.xsoftwareforge.xforgesql.builder;

/**
 * Enumerates the types of SQL JOIN operations. Each enum value corresponds to a specific type of SQL join,
 * and is associated with the appropriate SQL join keyword.
 *
 * @author Xearox
 * @version 1.13.0
 * @since 1.13.0
 */
public enum JoinType {
    INNER("INNER JOIN"),
    LEFT("LEFT JOIN"),
    RIGHT("RIGHT JOIN"),
    FULL("FULL OUTER JOIN"),
    CROSS("CROSS JOIN");

    private final String sql; // The SQL keyword for the join type.

    /**
     * Constructs a JoinType enumeration value with the specified SQL join keyword.
     *
     * @param sql The SQL keyword that corresponds to this join type.
     */
    JoinType(String sql) {
        this.sql = sql;
    }

    /**
     * Retrieves the SQL keyword associated with this join type.
     *
     * @return A string representing the SQL keyword for this join type.
     */
    public String getSql() {
        return this.sql;
    }
}
