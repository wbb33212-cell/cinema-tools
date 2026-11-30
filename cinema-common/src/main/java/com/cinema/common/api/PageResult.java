package com.cinema.common.api;

import java.util.List;

public record PageResult<T>(long total, List<T> records) {
}
