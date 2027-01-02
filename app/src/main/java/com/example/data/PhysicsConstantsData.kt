package com.example.data

object PhysicsConstantsData {
    val constants: List<PhysicsConstant> = listOf(
        PhysicsConstant("Acceleration due to gravity", "g", "10 m/s²"),
        PhysicsConstant("Universal gravitational constant", "G", "6.67 × 10⁻¹¹ N·m²/kg²"),
        PhysicsConstant("Density of water", "ρ", "1000 kg/m³ = 1 g/cm³"),
        PhysicsConstant("Atmospheric pressure", "P₀", "101 kPa (1.01 × 10⁵ Pa)"),
        PhysicsConstant("Coulomb's constant", "k", "9 × 10⁹ N·m²/C²"),
        PhysicsConstant("Permittivity of free space", "ε₀", "8.85 × 10⁻¹² C²/N·m²"),
        PhysicsConstant("Permeability of free space", "μ₀", "4π × 10⁻⁷ T·m/A"),
        PhysicsConstant("Elementary charge", "e", "1.6 × 10⁻¹⁹ C"),
        PhysicsConstant("Mass of Earth", "Mₑ", "5.97 × 10²⁴ kg (≈ 6×10²⁴)"),
        PhysicsConstant("Radius of Earth", "Rₑ", "6.4 × 10⁶ m (6370 km)"),
        PhysicsConstant("Mass of electron", "mₑ", "9.11 × 10⁻³¹ kg"),
        PhysicsConstant("Mass of proton", "mₚ", "1.67 × 10⁻²⁷ kg"),
        PhysicsConstant("Specific heat of water", "c_w", "4200 J/kg·K"),
        PhysicsConstant("Young's modulus for steel", "Y", "2 × 10¹¹ Pa"),
        PhysicsConstant("cos 30° = sin 60°", "trig", "√3/2 ≈ 0.866"),
        PhysicsConstant("sin 30° = cos 60°", "trig", "0.5"),
        PhysicsConstant("cos 37° = sin 53°", "trig", "0.8"),
        PhysicsConstant("sin 37° = cos 53°", "trig", "0.6"),
        PhysicsConstant("cos 45° = sin 45°", "trig", "√2/2 ≈ 0.707"),
    )

    val naturalSubjects: List<SubjectItem> = listOf(
        SubjectItem(
            id = "physics",
            name = "Physics",
            stream = StreamType.NATURAL,
            tagline = "2016 & 2017 E.C. Assessments",
            examCount = 15,
            questionCount = 648,
            isAvailable = true,
        ),
        SubjectItem(
            id = "biology",
            name = "Biology",
            stream = StreamType.NATURAL,
            tagline = "Grade 11 & 12 Entrance Questions",
            examCount = 14,
            questionCount = 1356,
            isAvailable = true,
        ),
        SubjectItem(
            id = "chemistry",
            name = "Chemistry",
            stream = StreamType.NATURAL,
            tagline = "2016 Model Exam",
            examCount = 1,
            questionCount = 70,
            isAvailable = true,
        ),
    )

    val socialSubjects: List<SubjectItem> = listOf(
        SubjectItem(
            id = "geography",
            name = "Geography",
            stream = StreamType.SOCIAL,
            tagline = "600 Entrance Model Questions",
            examCount = 10,
            questionCount = 600,
            isAvailable = true,
        ),
        SubjectItem(
            id = "economics",
            name = "Economics",
            stream = StreamType.SOCIAL,
            tagline = "8 Chapters • 453 Workbook Questions",
            examCount = 8,
            questionCount = 453,
            isAvailable = true,
        ),
        SubjectItem(
            id = "history",
            name = "History",
            stream = StreamType.SOCIAL,
            tagline = "2019 Shager Model Exam",
            examCount = 1,
            questionCount = 100,
            isAvailable = true,
        ),
    )
}
