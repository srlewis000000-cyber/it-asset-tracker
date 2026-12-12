package com.slewis.assettracker.model;

/** Lifecycle of a piece of equipment. RETIRED is a dead end. */
public enum AssetStatus {
    IN_STOCK, ASSIGNED, IN_REPAIR, RETIRED
}
