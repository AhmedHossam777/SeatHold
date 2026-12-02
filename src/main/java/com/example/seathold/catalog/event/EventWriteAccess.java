package com.example.seathold.catalog.event;

import com.example.seathold.common.exception.ForbiddenException;
import com.example.seathold.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class EventWriteAccess {
	private final EventRepository events;

	// this just says that the guy that made the event, is the only one to edit or delete it, except if he was an admin
	public EventRow require(long eventId, JwtAuthenticationToken caller) {
		EventRow event = events.findById(eventId)
		                       .orElseThrow(() -> new ResourceNotFoundException("event", eventId));
		var authorities = caller.getAuthorities();
		if (authorities.contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
			return event;
		}
		if (authorities.contains(new SimpleGrantedAuthority("ROLE_ORGANIZER"))
						&& Objects.equals(event.getOwnerId(), Long.valueOf(caller.getToken().getSubject()))) {
			return event;
		}
		throw new ForbiddenException("You cannot manage this event");
	}
}
