package com.xsoftwareforge.xforgesql.table;

/**
 * An assignment relative to the column's stored value, for use as a value in the
 * {@code what} map of {@link MySQLTable#updateValues(java.util.Map, java.util.Map)}.
 * Renders as {@code `col` = `col` + ?} with the operand bound as a parameter.
 *
 * <p>The operator is fixed by the static factories, so no caller-supplied text ever
 * reaches the SQL string.
 */
public final class Assignment {

    private final String operator;
    private final Object operand;

    private Assignment(String operator, Object operand) {
        this.operator = operator;
        this.operand = operand;
    }

    /** {@code `col` = `col` + ?} */
    public static Assignment increment(Object operand) {
        return new Assignment("+", operand);
    }

    /** {@code `col` = `col` - ?} */
    public static Assignment decrement(Object operand) {
        return new Assignment("-", operand);
    }

    public Object getOperand() {
        return operand;
    }

    String render(String quotedColumn) {
        return quotedColumn + " = " + quotedColumn + " " + operator + " ?";
    }

    @Override
    public String toString() {
        return "Assignment[" + operator + " " + operand + "]";
    }
}
