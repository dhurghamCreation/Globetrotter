package com.globetrotter.app.expense

/**
 * Writes trip data as a CSV file to a findable location on the platform
 * (Downloads on Desktop/Android, a browser download on the web). Returns a
 * human-friendly description of where it went, or null if writing failed
 * (callers then fall back to copying the JSON string instead).
 */
expect fun saveTripCsv(fileName: String, content: String): String?