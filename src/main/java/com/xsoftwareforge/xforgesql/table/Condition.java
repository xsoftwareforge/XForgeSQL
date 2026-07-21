package com.xsoftwareforge.xforgesql.table;

/**
 * A comparison condition, for use as a value in a {@code where} map of the structured
 * API ({@link MySQLTable#updateValues(java.util.Map, java.util.Map)},
 * {@link MySQLTable#getWhere(java.util.Map)}, {@link MySQLTable#deleteWhere(java.util.Map)}).
 * Renders as {@code `col` >= ?} with the operand bound as a parameter.
 *
 * <p>The operator is fixed by the static factories, so no caller-supplied text ever
 * reaches the SQL string.
 */
public final class Condition {

    private final String operator;
    private final Object operand;

    private Condition(String operator, Object operand) {
        this.operator = operator;
        this.operand = operand;
    }

    /** {@code `col` >= ?} */
    public static Condition atLeast(Object operand) {
        return new Condition(">=", operand);
    }

    /** {@code `col` <= ?} */
    public static Condition atMost(Object operand) {
        return new Condition("<=", operand);
    }

    /** {@code `col` > ?} */
    public static Condition greaterThan(Object operand) {
        return new Condition(">", operand);
    }

    /** {@code `col` < ?} */
    public static Condition lessThan(Object operand) {
        return new Condition("<", operand);
    }

    /** {@code `col` != ?} */
    public static Condition notEqual(Object operand) {
        return new Condition("!=", operand);
    }

    public Object getOperand() {
        return operand;
    }

    String render(String quotedColumn) {
        return quotedColumn + " " + operator + " ?";
    }

    @Override
    public String toString() {
        return "Condition[" + operator + " " + operand + "]";
    }
}
