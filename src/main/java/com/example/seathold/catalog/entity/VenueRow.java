package com.example.seathold.catalog.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "venues")
public class VenueRow extends CatalogRow {
	@Column(nullable = false, length = 120)
	String name;
}