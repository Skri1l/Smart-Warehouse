package com.skr1l.planning.exception;

import java.util.List;

public record ErrorResponse(int status, String message, List<String> details) {
}
