package com.example.seathold.catalog.service;

import com.example.seathold.catalog.dto.VenueRequestDto;
import com.example.seathold.catalog.dto.VenueResponseDto;
import com.example.seathold.catalog.entity.VenueRow;
import com.example.seathold.catalog.repository.VenueRepository;
import com.example.seathold.common.dto.PageDto;
import com.example.seathold.common.exception.AppException;
import com.example.seathold.common.exception.DatabaseConstraint;
import com.example.seathold.common.exception.ErrorCode;
import com.example.seathold.common.exception.ResourceNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional()
public class VenueService {
	private final VenueRepository venueRepository;

	private VenueRow required(Long id) {
		return venueRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("venue", id));
	}

	@Transactional(readOnly = true)
	public VenueResponseDto getOne(Long id) {
		VenueRow venueRow = required(id);
		return VenueResponseDto.from(venueRow);
	}

	@Transactional(readOnly = true)
	public PageDto<VenueResponseDto> getAll(int page, int size) {
		Page<VenueRow> venues = this.venueRepository.findAll(PageDto.request(page, size));

		return PageDto.from(venues.map(VenueResponseDto::from));
	}

	public VenueResponseDto create(VenueRequestDto venueRequestDto) {
		VenueRow venueRow = new VenueRow(venueRequestDto.name());
		return VenueResponseDto.from(venueRepository.save(venueRow));
	}

	public VenueResponseDto update(VenueRequestDto venueRequestDto, Long id) {
		VenueRow row = required(id);
		row.rename(venueRequestDto.name());
		return VenueResponseDto.from(row);
	}

	public void delete(Long id) {
		VenueRow row = required(id);
		try {
			venueRepository.delete(row);
			venueRepository.flush();
		} catch (DataIntegrityViolationException ex) {
			if (DatabaseConstraint.FOREIGN_KEY.matches(ex)) {
				throw new AppException(ErrorCode.RESOURCE_IN_USE, "Cannot delete a venue that still has events", ex);
			}
			throw ex;
		}
	}

}
