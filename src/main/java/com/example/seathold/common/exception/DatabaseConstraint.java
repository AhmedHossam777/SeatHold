package com.example.seathold.common.exception;

import java.sql.SQLException;

public enum DatabaseConstraint {
	UNIQUE("23505"),
	FOREIGN_KEY("23503");

	private final String sqlState;

	DatabaseConstraint(String sqlState) {
		this.sqlState = sqlState;
	}

	public boolean matches(Throwable failure) {
		for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql && sqlState.equals(sql.getSQLState())) {
				return true;
			}
		}
		return false;
	}
}
