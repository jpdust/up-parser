package com.upparser.controller;

import com.upparser.model.Itinerary;
import com.upparser.service.ItineraryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/itineraries")
public class ItineraryController {

    private final ItineraryService itineraryService;

    public ItineraryController(ItineraryService itineraryService) {
        this.itineraryService = itineraryService;
    }

    /**
     * Parses a travel document (PDF, DOCX, DOC, TXT, RTF) and persists the extracted
     * itinerary for the given user email address.
     *
     * @param file      the travel document to parse
     * @param userEmail the email address of the itinerary owner
     * @return the created itinerary
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Itinerary createItinerary(
            @RequestPart("file") MultipartFile file,
            @RequestParam("email") String userEmail) throws IOException {
        return itineraryService.createItinerary(file, userEmail);
    }

    /**
     * Retrieves all itineraries for the given user email address, ordered by
     * first departure date descending (newest first, oldest at the bottom).
     *
     * @param userEmail the email address of the itinerary owner
     * @return list of itineraries ordered by departure date descending
     */
    @GetMapping
    public List<Itinerary> getItineraries(@RequestParam("email") String userEmail) {
        return itineraryService.getItinerariesByEmail(userEmail);
    }
}
