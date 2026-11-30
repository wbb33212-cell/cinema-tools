package com.cinema.order.client;

import com.cinema.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "cinema-movie", url = "${cinema.movie.url:}")
public interface MovieClient {

    @GetMapping("/internal/screenings/{id}")
    Result<MovieScreening> getScreening(@PathVariable("id") Long id);

    @GetMapping("/internal/screenings/{id}/seats")
    Result<List<MovieSeat>> getSeats(@PathVariable("id") Long id);
}
