package com.upparser.service;

import com.upparser.dto.ParsedItineraryDto;
import com.upparser.model.HotelAccommodation;
import com.upparser.model.Itinerary;
import com.upparser.model.TripLeg;
import com.upparser.repository.ItineraryRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ItineraryService {

    private final ItineraryRepository repository;
    private final DocumentParserService parserService;

    public ItineraryService(ItineraryRepository repository, DocumentParserService parserService) {
        this.repository = repository;
        this.parserService = parserService;
    }

    public Itinerary createItinerary(MultipartFile file, String userEmail) throws IOException {
        ParsedItineraryDto parsed = parserService.parseDocument(file);

        List<TripLeg> tripLegs = convertTripLegs(parsed.getTripLegs());

        Itinerary itinerary = Itinerary.builder()
                .id(UUID.randomUUID().toString())
                .name(parsed.getName())
                .userEmail(userEmail)
                .tripLegs(tripLegs)
                .createdAt(LocalDateTime.now())
                .build();

        return repository.save(itinerary);
    }

    public List<Itinerary> getItinerariesByEmail(String email) {
        List<Itinerary> itineraries = repository.findByUserEmail(email);

        return itineraries.stream()
                .sorted(Comparator.comparing(
                        this::firstDepartureDateOf,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .collect(Collectors.toList());
    }

    private LocalDateTime firstDepartureDateOf(Itinerary itinerary) {
        if (itinerary.getTripLegs() == null || itinerary.getTripLegs().isEmpty()) {
            return null;
        }
        return itinerary.getTripLegs().stream()
                .map(TripLeg::getDepartureDate)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    private List<TripLeg> convertTripLegs(List<ParsedItineraryDto.ParsedTripLegDto> dtos) {
        if (dtos == null) {
            return Collections.emptyList();
        }
        return dtos.stream()
                .map(this::convertTripLeg)
                .collect(Collectors.toList());
    }

    private TripLeg convertTripLeg(ParsedItineraryDto.ParsedTripLegDto dto) {
        return TripLeg.builder()
                .departureAirport(dto.getDepartureAirport())
                .arrivalAirport(dto.getArrivalAirport())
                .departureDate(parseDate(dto.getDepartureDate()))
                .arrivalDate(parseDate(dto.getArrivalDate()))
                .hotelAccommodation(convertHotel(dto.getHotelAccommodation()))
                .build();
    }

    private HotelAccommodation convertHotel(ParsedItineraryDto.ParsedHotelDto dto) {
        if (dto == null) {
            return null;
        }
        return HotelAccommodation.builder()
                .hotelName(dto.getHotelName())
                .hotelAddress(dto.getHotelAddress())
                .hotelPhone(dto.getHotelPhone())
                .build();
    }

    private LocalDateTime parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException e) {
            // Fallback: try parsing as date-only and append midnight
            try {
                return LocalDateTime.parse(dateStr + "T00:00:00",
                        DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException ex) {
                return null;
            }
        }
    }
}
