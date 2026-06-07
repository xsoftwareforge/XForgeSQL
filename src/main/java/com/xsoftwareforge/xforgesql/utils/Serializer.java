package com.xsoftwareforge.xforgesql.utils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import javax.xml.bind.DatatypeConverter;

import com.xsoftwareforge.xforgesql.ConnectionManager;

public class Serializer {

	/**
	 * Baseline filter applied when no {@link ConfigValues#DESERIALIZATION_FILTER_PATTERN}
	 * is configured: bounds graph size/depth to mitigate deserialization DoS without
	 * restricting which classes may be deserialized.
	 */
	private static final String DEFAULT_FILTER_PATTERN =
			"maxbytes=10000000;maxdepth=64;maxrefs=100000;maxarray=100000";

	public static String serialize(Object obj) {

		try {
		    ByteArrayOutputStream out = new ByteArrayOutputStream();
		    ObjectOutputStream os = new ObjectOutputStream(out);
		    os.writeObject(obj);
		    return DatatypeConverter.printHexBinary(out.toByteArray());
		} catch (IOException e) {
			ConnectionManager.handleException(e, false);
		}

		return null;

	}

	public static Object deserialize(String hex) {

		try (ObjectInputStream is = new ObjectInputStream(
				new ByteArrayInputStream(DatatypeConverter.parseHexBinary(hex)))) {
			is.setObjectInputFilter(buildInputFilter());
			return is.readObject();
		} catch (IOException | ClassNotFoundException e) {
			ConnectionManager.handleException(e, false);
		}

		return null;

	}

	/**
	 * Builds the {@link ObjectInputFilter} for {@link #deserialize(String)} from
	 * {@link ConfigValues#DESERIALIZATION_FILTER_PATTERN}, falling back to a
	 * resource-limit baseline when none is configured.
	 */
	private static ObjectInputFilter buildInputFilter() {
		String pattern = ConfigValues.DESERIALIZATION_FILTER_PATTERN;
		if (pattern == null || pattern.isBlank()) {
			return ObjectInputFilter.Config.createFilter(DEFAULT_FILTER_PATTERN);
		}
		return ObjectInputFilter.Config.createFilter(pattern);
	}

}
