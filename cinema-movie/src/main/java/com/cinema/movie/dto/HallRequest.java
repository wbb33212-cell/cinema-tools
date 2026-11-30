package com.cinema.movie.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record HallRequest(
        @NotBlank @Size(max = 32) String name,
        @NotNull @Min(1) @Max(26) Integer rowCount,
        @NotNull @Min(1) @Max(30) Integer colCount) {
}
