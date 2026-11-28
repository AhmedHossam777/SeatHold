package com.example.seathold.catalog.venue;

import com.example.seathold.catalog.shared.CatalogRow;

import jakarta.persistence.*;
import lombok.Getter;

@Getter
@Entity
@Table(name = "venues")
public class VenueRow extends CatalogRow {
	@Column(nullable = false, length = 120)
	private String name;

	protected VenueRow() {
	}

	public VenueRow(String name) {
		rename(name);
	}

	public void rename(String name) {
		this.name = name.strip();
	}
}
