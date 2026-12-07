package com.example.model

object DefaultRosterData {
    const val ALL_CLASSES = "All Classes"

    val CLASSES = listOf(
        "Class I (Nazira 1 A)",
        "Class II (Nazira 1 B)",
        "Class III (Nazira 2 A)",
        "Class IV (Nazira 2 B)",
        "Class V (Edadia)",
        "Class VI (Sanwia Ula)",
        "Class VII (Sanwia Sania)",
        "Class VIII (Sanwia Salisa)",
        "Class IX (Sanwia Rabia)",
        "Class X (Sanwia Khamsa)",
        "Class XI (ALIA ULA)",
        "Hifz",
        "Khususi 1",
        "khususi 2"
    )

    val DEFAULT_STUDENTS = listOf(
        StudentImportRow(1, "MKU/26/648", "SK MASUD", "Class I (Nazira 1 A)", sunday = "A", monday = "A"),
        StudentImportRow(2, "MKU/26/649", "SK ARIYAN", "Class I (Nazira 1 A)", sunday = "P", monday = "P"),
        StudentImportRow(3, "MKU/26/661", "AKIL KHAN", "Class I (Nazira 1 A)", sunday = "A", monday = "A"),
        StudentImportRow(4, "MKU/26/671", "SEKH ARMAN", "Class I (Nazira 1 A)", sunday = "P", monday = "P"),
        StudentImportRow(5, "MKU/26/674", "ARIYANA MONDOL", "Class I (Nazira 1 A)", sunday = "P", monday = "P"),
        StudentImportRow(12, "MKU/23/460", "ARMAN KHAN", "Class II (Nazira 1 B)", sunday = "P", monday = "P"),
        StudentImportRow(13, "MKU/24/512", "SK MUJAHID", "Class II (Nazira 1 B)", sunday = "A", monday = "A"),
        StudentImportRow(14, "MKU/25/571", "Sanwaj Khan", "Class II (Nazira 1 B)", sunday = "A", monday = "P"),
        StudentImportRow(134, "MKU/19/74", "SK REJAUL", "khususi 2", sunday = "A", monday = "P"),
        StudentImportRow(135, "MKU/24/535", "TAQI TAJWAR FAKIR", "khususi 2", sunday = "P", monday = "P")
    )
}
