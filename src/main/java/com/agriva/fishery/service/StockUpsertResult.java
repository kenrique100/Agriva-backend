package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.response.PondStockResponse;

public record StockUpsertResult(PondStockResponse stock, boolean created) {}