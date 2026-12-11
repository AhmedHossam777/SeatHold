package com.example.seathold.catalog.availability;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
@RequiredArgsConstructor
public class AvailabilityRepository {
	private final JdbcTemplate db;

	// this get a snapshot of the current state inside the event_cache_revision table, you will get event revision, seat
	// revision and time of the database
	public Snapshot snapshot(long eventId) {
		return db.queryForObject("""
						select summary_revision, seat_revision, statement_timestamp()
						from event_cache_revision where event_id=?
						""", (rs, i) -> new Snapshot(rs.getLong(1), rs.getLong(2),
						rs.getTimestamp(3).toInstant()), eventId);
	}

	//* the next two methods are important to construct a view as they get us a summary of the event like id, name and
	//* start date and the other one get us the current available seats of that event in specific time

	// this is just to get summary of the event, just the title and start date, so if it's expired it's fine, just a
	// simple query
	public Document summary(long id) {
		return db.queryForObject("""
						select jsonb_build_object('id',id,'title',title,'startsAt',starts_at)::text
						from events where id=?
						""", (rs, i) -> new Document(rs.getString(1), null), id);
	}

	// this to get the current available seats of specific event in a specific time
	public Document seats(long id, Instant now) {
		return db.queryForObject("""
						select coalesce(jsonb_agg(jsonb_build_object('id',s.id,'label',s.label,
						    'state',case
						    when s.checkout_state = 'SOLD' then 'SOLD'
						    when s.checkout_state = 'CHECKOUT' or h.expires_at > ? then 'HELD'
						    else 'AVAILABLE' end)
						    order by s.id) filter(where s.id is not null),'[]'::jsonb)::text,
						    min(h.expires_at) filter(where s.checkout_state = 'OPEN' and h.expires_at > ?)
						from events e left join seats s on s.event_id=e.id
						left join seat_hold h on h.id=s.hold_id where e.id=? group by e.id
						""", (rs, i) -> {
			var end = rs.getTimestamp(2);
			return new Document(rs.getString(1), end == null ? null : end.toInstant());
		}, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), id);
	}

	public record Snapshot(long summaryRevision, long seatRevision, Instant now) {}

	public record Document(String json, Instant deadline) {}
}
