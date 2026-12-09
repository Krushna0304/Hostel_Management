package com.krunity.HostelManagment.dto;

import java.util.List;
public record SecurityEventPage(List<SecurityEventDto> events, int currentPage, int pageSize,
                                long totalElements, int totalPages, boolean hasNextPage,
                                boolean hasPreviousPage) {}
