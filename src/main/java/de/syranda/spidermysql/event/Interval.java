package de.syranda.spidermysql.event;

/**
 * Enum to handle event intervals
 * 
 * @author Boris
 *
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public enum Interval {

    YEAR, QUARTER, MONTH, DAY, HOUR, MINUTE,
    WEEK, SECOND, YEAR_MONTH, DAY_HOUR, DAY_MINUTE,
    DAY_SECOND, HOUR_MINUTE, HOUR_SECOND, MINUTE_SECOND

}
