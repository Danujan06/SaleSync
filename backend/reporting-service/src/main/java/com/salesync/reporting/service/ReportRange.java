package com.salesync.reporting.service;

import java.time.LocalDate;

public record ReportRange(
        LocalDate currentFrom,
        LocalDate currentTo,
        LocalDate previousFrom,
        LocalDate previousTo) {}
