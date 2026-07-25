package com.telco_ocs.OCS.services;

import java.util.List;

import com.telco_ocs.OCS.entity.Event;
import com.telco_ocs.OCS.helper.EventDto;

public interface EventService {
	List<Event> findAllEvents(Integer mvnoId);
	Event saveEvent(EventDto eventDto, Integer mvnoId);
	Event udpateEvent(EventDto eventDto, Integer mvnoId);
	void deleteEvent(Long eventId, Integer mvnoId);
	List<Event> findByName(String name, Integer mvnoId);
	Event findEventById(Long id, Integer mvnoId);
}
