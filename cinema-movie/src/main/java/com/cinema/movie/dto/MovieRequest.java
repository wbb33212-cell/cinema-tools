package com.cinema.movie.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record MovieRequest(
        @NotBlank String title,
        String posterUrl,
        @NotNull @Min(1) @Max(600) Integer durationMin,
        String description,
        LocalDate releaseDate,
        String status) {
}
