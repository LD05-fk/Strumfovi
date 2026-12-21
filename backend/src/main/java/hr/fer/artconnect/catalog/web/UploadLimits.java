package hr.fer.artconnect.catalog.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UploadLimits(
        @Min(value = 102400, message = "Veličina slike djela mora biti najmanje 102400 bajtova.")
        @Max(value = 52428800, message = "Veličina slike djela smije biti najviše 52428800 bajtova.")
        long artworkMaxImageBytes,
        @Min(value = 1, message = "Broj slika djela mora biti najmanje 1.")
        @Max(value = 10, message = "Broj slika djela smije biti najviše 10.")
        int artworkMaxImages,
        @Min(value = 102400, message = "Veličina slike prijave mora biti najmanje 102400 bajtova.")
        @Max(value = 52428800, message = "Veličina slike prijave smije biti najviše 52428800 bajtova.")
        long applicationMaxImageBytes,
        @Min(value = 102400, message = "Veličina PDF-a mora biti najmanje 102400 bajtova.")
        @Max(value = 52428800, message = "Veličina PDF-a smije biti najviše 52428800 bajtova.")
        long applicationMaxPdfBytes,
        @Min(value = 1, message = "Broj datoteka prijave mora biti najmanje 1.")
        @Max(value = 30, message = "Broj datoteka prijave smije biti najviše 30.")
        int applicationMaxFiles) {
}
