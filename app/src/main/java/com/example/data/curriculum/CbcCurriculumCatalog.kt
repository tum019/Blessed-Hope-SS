package com.example.data.curriculum

import com.example.data.model.CloudHomework
import com.example.data.model.CloudQuiz
import com.example.data.model.CloudQuizQuestion
import com.example.data.model.CloudStudyResource

data class CbcQuizPack(
    val quiz: CloudQuiz,
    val questions: List<CloudQuizQuestion>
)

data class CbcSubjectPack(
    val slug: String,
    val subject: String,
    val resource: CloudStudyResource,
    val quizPack: CbcQuizPack,
    val homework: CloudHomework
)

object CbcCurriculumCatalog {

    val defaultClasses: List<String> = listOf(
        "Senior 1",
        "Senior 2",
        "Senior 3",
        "Senior 4",
        "Senior 5",
        "Senior 6"
    )

    val compulsorySubjects: List<String> = listOf(
        "English Language",
        "Mathematics",
        "Physics",
        "Chemistry",
        "Biology",
        "History & Political Education",
        "Geography",
        "CRE",
        "Entrepreneurship",
        "Agriculture",
        "Computer Studies",
        "Art and Design",
        "Luganda",
        "Kiswahili",
        "Physical Education"
    )

    val subjectPacks: List<CbcSubjectPack> = listOf(
        // 1. ENGLISH LANGUAGE
        CbcSubjectPack(
            slug = "english_language",
            subject = "English Language",
            resource = CloudStudyResource(
                id = "cbc_res_english_language",
                title = "Functional Writing, Summary & Debate Skills",
                subject = "English Language",
                grade = "Senior 3",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Humanities & Languages Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF LANGUAGES — COMPETENCY-BASED ENGLISH NOTES

                    1. LEARNING OUTCOMES
                    By the end of this unit, the learner should be able to:
                    • Plan, draft, and edit formal functional documents (official letters, minutes, memos, and reports).
                    • Extract main ideas accurately during summary writing within a strict word limit.
                    • Construct persuasive arguments supported by evidence in structured school debates.

                    2. FUNCTIONAL WRITING ESSENTIALS
                    Functional writing communicates specific information for real-life situations in school, business, and civic life. Unlike creative stories, clarity, register, and layout determine how effectively your message is received.

                    A. Official / Formal Letter Layout:
                    1. Sender's Address & Date (top right or left block format, no sender name above the address).
                    2. Recipient's Title & Address (e.g., The Head Teacher, Blessed Hope S.S Nakaseke, P.O. Box 142, Luweero/Nakaseke).
                    3. Salutation: "Dear Sir/Madam," (if name is unknown) or "Dear Mr. Kiggundu," (when known).
                    4. Reference Heading (RE:): Written in bold or underlined uppercase summarizing the purpose in one line.
                    5. Body Paragraphs:
                       • Opening paragraph: State your purpose immediately.
                       • Middle paragraph(s): Provide facts, dates, evidence, or requested actions politely.
                       • Closing paragraph: Reiterate appreciation or expected response date.
                    6. Sign-off: "Yours faithfully," (when "Dear Sir/Madam") or "Yours sincerely," (when named), followed by signature, printed full name, and designation/class.

                    B. Writing Minutes of a Club or Prefects' Meeting:
                    Minutes serve as the official legal and administrative record of decisions reached:
                    • Title: Name of group, date, venue, and time.
                    • Attendance: Present, Apologies, Absent.
                    • Agenda items numbered sequentially: Min 1/2026: Prayer & Opening Remarks, Min 2/2026: Matters Arising, New Business, and A.O.B. (Any Other Business).
                    • Always write minutes in the past tense and reported speech (e.g., "The Chairperson informed members that...").

                    3. SUMMARY WRITING STRATEGY (UNEB / CBC)
                    • Step 1: Read the prompt carefully to note what to include and what to ignore (word limit is normally 50–80 words).
                    • Step 2: Scan the passage and underline only key points directly answering the prompt.
                    • Step 3: Write a rough draft combining points with smooth conjunctions ("moreover", "consequently", "in addition"), omitting illustrations, repetitions, and direct quotations.
                    • Step 4: Count every word accurately and write the clean fair copy in one continuous paragraph.

                    4. QUICK SELF-CHECK REVISION
                    1. What closing salutation matches "Dear Sir/Madam"?
                    2. Why should minutes always be written in reported speech and past tense?
                    3. Draft a 5-line formal request to the School Bursar or Sports Patron requesting equipment for the House Athletics Meet.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_english_language",
                    title = "English CBC: Functional Writing & Grammar",
                    subject = "English Language",
                    grade = "Senior 3",
                    authorName = "BHSS Humanities & Languages Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_eng_1",
                        quizId = "cbc_quiz_english_language",
                        questionText = "Which complimentary close correctly pairs with the salutation 'Dear Sir/Madam,' in a formal letter?",
                        optionA = "Yours sincerely,",
                        optionB = "Yours faithfully,",
                        optionC = "With warm regards,",
                        optionD = "Your lovely student,",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_eng_2",
                        quizId = "cbc_quiz_english_language",
                        questionText = "In what tense and speech form are official meeting minutes always recorded?",
                        optionA = "Future tense and direct speech",
                        optionB = "Present continuous tense",
                        optionC = "Past tense and reported speech",
                        optionD = "Imperative mood",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_eng_3",
                        quizId = "cbc_quiz_english_language",
                        questionText = "When writing a UNEB summary answer, which element should be left out of the fair copy?",
                        optionA = "Core topic points",
                        optionB = "Connecting transitions",
                        optionC = "Wordy examples and repeated phrases",
                        optionD = "Clear subject nouns",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_eng_4",
                        quizId = "cbc_quiz_english_language",
                        questionText = "Identify the grammatically correct sentence:",
                        optionA = "Neither the students nor the teacher were late.",
                        optionB = "Neither the students nor the teacher was late.",
                        optionC = "Each of the prefects have a timetable.",
                        optionD = "The committee are agreeing on every item yesterday.",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_english_language",
                title = "Formal Speech & Meeting Minutes Task",
                subject = "English Language",
                grade = "Senior 3",
                description = "As Secretary of the BHSS Environmental Club, write a concise 1-page set of minutes covering tree planting around Nakaseke campus, and attach a 60-word summary of why indigenous shade trees matter.",
                dueDate = "Nov 28, 2026",
                postedByUser = "BHSS Languages Dept"
            )
        ),

        // 2. MATHEMATICS
        CbcSubjectPack(
            slug = "mathematics",
            subject = "Mathematics",
            resource = CloudStudyResource(
                id = "cbc_res_mathematics",
                title = "Quadratic Equations, Column Vectors & Bearings",
                subject = "Mathematics",
                grade = "Senior 4",
                estimatedReadTime = "6 mins",
                authorName = "BHSS Mathematics Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF MATHEMATICS — S.4 CBC REVISION HANDBOOK

                    1. QUADRATIC EQUATIONS & GRAPHS
                    A quadratic equation takes the standard form: Ax² + Bx + C = 0 (where A ≠ 0).

                    Methods of Solving:
                    • Factorization: Find two numbers whose sum is B and product is A × C.
                    • Completing the Square: Rewrite into (x + p)² = q and take square roots.
                    • Quadratic Formula: x = [-B ± √(B² - 4AC)] / 2A.

                    The Discriminant (D = B² - 4AC):
                    • D > 0: Two distinct real roots (curve cuts the x-axis twice).
                    • D = 0: One repeated real root (curve touches the x-axis at its vertex).
                    • D < 0: No real roots (curve does not cross the x-axis).

                    Worked Example: Solve 2x² - 5x - 3 = 0
                    • Product = 2 × (-3) = -6, Sum = -5 → numbers are -6 and +1.
                    • 2x² - 6x + x - 3 = 0 → 2x(x - 3) + 1(x - 3) = 0 → (2x + 1)(x - 3) = 0.
                    • Therefore x = -0.5 or x = 3.

                    2. COLUMN VECTORS IN TWO DIMENSIONS
                    A vector has both magnitude (size) and direction. Written as a column vector v = (x, y):
                    • Addition: (x₁, y₁) + (x₂, y₂) = (x₁ + x₂, y₁ + y₂).
                    • Scalar Multiplication: k(x, y) = (kx, ky).
                    • Magnitude (Length): |v| = √(x² + y²).
                    Example: If vector AB = (6, 8), its magnitude |AB| = √(6² + 8²) = √(36 + 64) = √100 = 10 units.

                    Position Vectors:
                    Vector AB = OB - OA = b - a, where O is the origin (0, 0).

                    3. THREE-FIGURE BEARINGS & TRIGONOMETRY
                    Bearings are measured clockwise from True North (000°) using three digits:
                    • East = 090°, South = 180°, West = 270°.
                    • Back Bearing Rule: If bearing of B from A is θ < 180°, bearing of A from B = θ + 180°. If θ ≥ 180°, subtract 180°.
                    • In right-angled triangles remember SOH-CAH-TOA:
                      sin(θ) = Opp/Hyp, cos(θ) = Adj/Hyp, tan(θ) = Opp/Adj.

                    4. PRACTICAL NAKASEKE SURVEY CHALLENGE
                    A farmer walks 12 km North from Kiwoko trading centre and then 5 km East. Calculate his shortest straight-line distance back (√(12² + 5²) = 13 km) and find his bearing from the starting point.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_mathematics",
                    title = "S.4 Math: Quadratics, Vectors & Bearings",
                    subject = "Mathematics",
                    grade = "Senior 4",
                    authorName = "BHSS Mathematics Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_math_1",
                        quizId = "cbc_quiz_mathematics",
                        questionText = "What is the magnitude of the column vector v = (6, 8)?",
                        optionA = "14 units",
                        optionB = "10 units",
                        optionC = "48 units",
                        optionD = "7 units",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_math_2",
                        quizId = "cbc_quiz_mathematics",
                        questionText = "If the bearing of Nakaseke Town from Luweero is 295°, what is the bearing of Luweero from Nakaseke Town?",
                        optionA = "115°",
                        optionB = "065°",
                        optionC = "180°",
                        optionD = "025°",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_math_3",
                        quizId = "cbc_quiz_mathematics",
                        questionText = "For a quadratic equation Ax² + Bx + C = 0 to have two equal (repeated) real roots, what must be true?",
                        optionA = "B² - 4AC > 0",
                        optionB = "B² - 4AC < 0",
                        optionC = "B² - 4AC = 0",
                        optionD = "A = 0",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_math_4",
                        quizId = "cbc_quiz_mathematics",
                        questionText = "What are the roots of x² - 7x + 12 = 0?",
                        optionA = "x = -3 or x = -4",
                        optionB = "x = 3 or x = 4",
                        optionC = "x = 2 or x = 6",
                        optionD = "x = 1 or x = 12",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_mathematics",
                title = "Quadratic Curves & Vector Displacement Set",
                subject = "Mathematics",
                grade = "Senior 4",
                description = "Plot y = x² - 2x - 3 for -2 ≤ x ≤ 4 on graph paper, state its minimum turning point, and solve vector PQ = OQ - OP given P(2, -5) and Q(8, 3).",
                dueDate = "Nov 26, 2026",
                postedByUser = "BHSS Mathematics Dept"
            )
        ),

        // 3. PHYSICS
        CbcSubjectPack(
            slug = "physics",
            subject = "Physics",
            resource = CloudStudyResource(
                id = "cbc_res_physics",
                title = "Electricity, Semiconductors & Logic Gates",
                subject = "Physics",
                grade = "Senior 4",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Natural Sciences Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF PHYSICS — S.4 ELECTRONICS & CIRCUITS

                    1. OHM'S LAW & ELECTRICAL CIRCUITS
                    Ohm's Law states that the electric current (I) flowing through a metallic conductor is directly proportional to the potential difference (V) across its ends, provided temperature and physical conditions remain constant:
                    V = I × R   (Units: V in Volts, I in Amperes, R in Ohms Ω).

                    • Series Resistors: R_total = R₁ + R₂ + R₃ (Current is identical everywhere).
                    • Parallel Resistors: 1/R_total = 1/R₁ + 1/R₂ (Voltage across each branch is identical).
                    • Electrical Power: P = V × I = I²R = V²/R (in Watts).

                    2. THERMIONIC EMISSION & CATHODE RAY OSCILLOSCOPE (CRO)
                    Thermionic emission is the liberation of free electrons from a heated metal filament (cathode). In a CRO, an electron gun accelerates electrons through anodes toward a fluorescent screen, displaying alternating current waveforms and measuring short time intervals.

                    3. SEMICONDUCTORS & DOPING
                    • Intrinsic semiconductors (pure Silicon or Germanium) have moderate conductivity.
                    • N-Type Semiconductor: Doped with pentavalent Group V atoms (e.g., Phosphorus, Arsenic). Majority carriers are negatively charged electrons.
                    • P-Type Semiconductor: Doped with trivalent Group III atoms (e.g., Boron, Indium). Majority carriers are positively charged holes.
                    • P-N Junction Diode: Allows current to flow easily only under forward bias (converting AC to DC in battery chargers and solar inverters used on campus).

                    4. DIGITAL LOGIC GATES (BOOLEAN CONTROL)
                    • AND Gate (Y = A · B): Output is 1 only when BOTH A and B are 1.
                    • OR Gate (Y = A + B): Output is 1 when at least ONE input is 1.
                    • NOT Gate (Y = A'): Inverts input (0 becomes 1, 1 becomes 0).
                    • NAND Gate (Y = (A · B)'): Output is 0 only when all inputs are 1 (universal gate).
                    • NOR Gate (Y = (A + B)'): Output is 1 only when all inputs are 0.

                    5. PRACTICAL APPLICATION
                    Solar streetlights in Nakaseke combine an LDR (light-dependent resistor) and a NOT/AND gate logic controller so LED lamps switch ON automatically when darkness falls and battery charge is safe.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_physics",
                    title = "Senior 4 Physics: Electronics & Circuits",
                    subject = "Physics",
                    grade = "Senior 4",
                    authorName = "BHSS Natural Sciences Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_phy_1",
                        quizId = "cbc_quiz_physics",
                        questionText = "What is the emission of electrons from a heated metal filament called?",
                        optionA = "Photoelectric effect",
                        optionB = "Thermionic emission",
                        optionC = "Nuclear fission",
                        optionD = "Electrolysis",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_phy_2",
                        quizId = "cbc_quiz_physics",
                        questionText = "Which semiconductor is formed by doping Silicon with Boron (Group III)?",
                        optionA = "P-Type semiconductor",
                        optionB = "N-Type semiconductor",
                        optionC = "Superconductor",
                        optionD = "Insulator",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_phy_3",
                        quizId = "cbc_quiz_physics",
                        questionText = "Which digital logic gate outputs 0 if and only if all inputs are 1?",
                        optionA = "OR Gate",
                        optionB = "AND Gate",
                        optionC = "NAND Gate",
                        optionD = "NOR Gate",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_phy_4",
                        quizId = "cbc_quiz_physics",
                        questionText = "A 12V school solar battery drives a 4Ω resistor. What current flows through the resistor?",
                        optionA = "48 A",
                        optionB = "0.33 A",
                        optionC = "3 A",
                        optionD = "8 A",
                        correctAnswer = "C"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_physics",
                title = "Logic Gates Truth Tables & Solar Load",
                subject = "Physics",
                grade = "Senior 4",
                description = "Draw 2-input truth tables and circuit symbols for AND, OR, NAND, and NOR gates, and compute total resistance for two 6Ω lamps connected in parallel.",
                dueDate = "Nov 27, 2026",
                postedByUser = "BHSS Physics Dept"
            )
        ),

        // 4. CHEMISTRY
        CbcSubjectPack(
            slug = "chemistry",
            subject = "Chemistry",
            resource = CloudStudyResource(
                id = "cbc_res_chemistry",
                title = "Mole Concept, Volumetric Titrations & Salts",
                subject = "Chemistry",
                grade = "Senior 4",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Chemistry Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF CHEMISTRY — MOLE CONCEPT & TITRATION GUIDE

                    1. THE MOLE & MOLAR MASS
                    One mole of any substance contains Avogadro's constant of particles (6.02 × 10²³).
                    • Number of moles (n) = Mass in grams (m) / Molar mass (Mr).
                    • Molarity (M) = Moles of solute / Volume of solution in dm³ (1 dm³ = 1000 cm³).
                    • Mass Concentration (g/dm³) = Molarity (mol/dm³) × Molar Mass (g/mol).

                    2. VOLUMETRIC ANALYSIS (ACID-BASE TITRATION)
                    • Titrant: Solution placed in the burette (commonly standard HCl or H₂SO₄).
                    • Analyte: Measured via pipette into a conical flask (commonly NaOH or Na₂CO₃).
                    • Methyl Orange Indicator: Yellow in alkali, pink-red in acid, orange at endpoint (ideal for strong acid + weak base like Na₂CO₃).
                    • Phenolphthalein Indicator: Pink in alkali, colourless in acid (ideal for strong base + weak/strong acid).

                    Worked Stoichiometry Calculation:
                    25.0 cm³ of 0.1 M NaOH neutralizes 20.0 cm³ of HCl:
                    Equation: NaOH(aq) + HCl(aq) → NaCl(aq) + H₂O(l)  (1:1 ratio).
                    Moles of NaOH = (25.0 / 1000) × 0.1 = 0.0025 mol.
                    Moles of HCl = 0.0025 mol.
                    Molarity of HCl = 0.0025 / (20.0 / 1000) = 0.125 mol/dm³.

                    3. PREPARATION OF SOLUBLE & INSOLUBLE SALTS
                    • Soluble salts (NaCl, CuSO₄, ZnSO₄): Prepared by reacting acid with excess metal, metal oxide, or carbonate (or titration for Group I alkalis), followed by filtration and crystallization.
                    • Insoluble salts (BaSO₄, PbCl₂, CaCO₃): Prepared by Double Decomposition (Precipitation) by mixing two soluble aqueous solutions, filtering, washing, and drying the precipitate.

                    4. ENVIRONMENTAL CHEMISTRY IN UGANDA
                    Testing borehole water hardness in Nakaseke distinguishes temporary hardness (calcium hydrogencarbonate, removed by boiling) from permanent hardness (calcium sulfate, removed by washing soda or ion exchange).
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_chemistry",
                    title = "Chemistry: Titrations, Moles & Salts",
                    subject = "Chemistry",
                    grade = "Senior 4",
                    authorName = "BHSS Chemistry Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_chem_1",
                        quizId = "cbc_quiz_chemistry",
                        questionText = "Which method best prepares an insoluble salt such as Barium Sulfate (BaSO₄)?",
                        optionA = "Neutralization titration",
                        optionB = "Double decomposition (Precipitation)",
                        optionC = "Fractional distillation",
                        optionD = "Direct synthesis in air",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_chem_2",
                        quizId = "cbc_quiz_chemistry",
                        questionText = "What colour is Phenolphthalein indicator in an alkaline NaOH solution?",
                        optionA = "Colourless",
                        optionB = "Bright blue",
                        optionC = "Pink / Magenta",
                        optionD = "Green",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_chem_3",
                        quizId = "cbc_quiz_chemistry",
                        questionText = "How many moles are contained in 8.0 g of Sodium Hydroxide (NaOH, Mr = 40)?",
                        optionA = "0.2 moles",
                        optionB = "5.0 moles",
                        optionC = "0.4 moles",
                        optionD = "2.0 moles",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_chem_4",
                        quizId = "cbc_quiz_chemistry",
                        questionText = "Which salt causes temporary hardness of water that can be removed simply by boiling?",
                        optionA = "Sodium chloride",
                        optionB = "Calcium hydrogencarbonate",
                        optionC = "Potassium nitrate",
                        optionD = "Copper(II) sulfate",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_chemistry",
                title = "Titration Mole Ratio & Hardness Investigation",
                subject = "Chemistry",
                grade = "Senior 4",
                description = "Calculate the molarity of 25.0 cm³ H₂SO₄ needed to neutralize 25.0 cm³ of 0.2M NaOH, and outline a lab procedure to remove permanent water hardness.",
                dueDate = "Nov 29, 2026",
                postedByUser = "BHSS Chemistry Dept"
            )
        ),

        // 5. BIOLOGY
        CbcSubjectPack(
            slug = "biology",
            subject = "Biology",
            resource = CloudStudyResource(
                id = "cbc_res_biology",
                title = "Cell Physiology, Enzymes, Osmosis & Genetics",
                subject = "Biology",
                grade = "Senior 2",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Biology Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF BIOLOGICAL SCIENCES — CBC STUDY COMPENDIUM

                    1. CELL ULTRASTRUCTURE & SPECIALIZATION
                    • Nucleus: Controls cellular activities and carries genetic DNA on chromosomes.
                    • Mitochondria: Site of aerobic respiration releasing ATP energy for muscle contraction and active transport.
                    • Chloroplasts (plants only): Contain chlorophyll to trap sunlight for photosynthesis.
                    • Cellulose Cell Wall: Provides rigid turgor support in plant cells; absent in animal cells.

                    2. MOVEMENT OF MATERIALS (DIFFUSION, OSMOSIS & ACTIVE TRANSPORT)
                    • Diffusion: Net movement of molecules from a region of higher concentration to lower concentration down a gradient (e.g., oxygen entering alveoli).
                    • Osmosis: Movement of water molecules from a dilute (high water potential) solution to a concentrated (low water potential) solution across a selectively permeable membrane.
                    • Plasmolysis: When a plant cell placed in concentrated salt/sugar solution loses water and the cytoplasm shrinks away from the cell wall.
                    • Active Transport: Movement of mineral ions against a concentration gradient using ATP energy (e.g., root hair cells absorbing nitrates from soil).

                    3. ENZYMES AS BIOLOGICAL CATALYSTS
                    Enzymes are protein catalysts that speed up metabolic reactions without being used up:
                    • Lock-and-Key Hypothesis: Only a substrate matching the enzyme's active site can bind.
                    • Optimum Temperature: Human enzymes peak around 37°C; above 55°C they denature permanently.
                    • pH Sensitivity: Pepsin in the stomach prefers acidic pH (~2.0), while salivary amylase works best near neutral pH (~7.0).

                    4. CLASSIFICATION & ECOLOGY
                    Carl Linnaeus's Binomial Nomenclature names organisms using Genus (capitalized) followed by species (lowercase), e.g., Zea mays (maize) or Homo sapiens. Five kingdoms: Monera, Protista, Fungi, Plantae, Animalia.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_biology",
                    title = "Biology: Cell Transport & Enzymes",
                    subject = "Biology",
                    grade = "Senior 2",
                    authorName = "BHSS Biology Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_bio_1",
                        quizId = "cbc_quiz_biology",
                        questionText = "Which organelle is responsible for aerobic respiration and ATP production?",
                        optionA = "Ribosome",
                        optionB = "Golgi body",
                        optionC = "Mitochondrion",
                        optionD = "Vacuole",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_bio_2",
                        quizId = "cbc_quiz_biology",
                        questionText = "What happens to a plant cell placed in a strongly concentrated sugar solution?",
                        optionA = "It bursts due to excess water intake",
                        optionB = "It becomes plasmolysed as water leaves by osmosis",
                        optionC = "It undergoes photosynthesis faster",
                        optionD = "Nothing changes at all",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_bio_3",
                        quizId = "cbc_quiz_biology",
                        questionText = "At what pH range does stomach enzyme Pepsin work most efficiently?",
                        optionA = "Strongly acidic (~pH 2)",
                        optionB = "Strongly alkaline (~pH 11)",
                        optionC = "Neutral (~pH 7)",
                        optionD = "Mildly alkaline (~pH 8.5)",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_bio_4",
                        quizId = "cbc_quiz_biology",
                        questionText = "Which process requires ATP energy to absorb mineral nitrates into root hair cells against a gradient?",
                        optionA = "Osmosis",
                        optionB = "Transpiration pull",
                        optionC = "Diffusion",
                        optionD = "Active transport",
                        correctAnswer = "D"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_biology",
                title = "Irish Potato Osmosis Lab Report",
                subject = "Biology",
                grade = "Senior 2",
                description = "Explain why fresh potato strips become firm in distilled water yet flaccid in 20% sucrose solution, referencing water potential and turgor pressure.",
                dueDate = "Nov 30, 2026",
                postedByUser = "BHSS Biology Dept"
            )
        ),

        // 6. HISTORY & POLITICAL EDUCATION
        CbcSubjectPack(
            slug = "history_political_education",
            subject = "History & Political Education",
            resource = CloudStudyResource(
                id = "cbc_res_history_political_education",
                title = "Pre-Colonial Kingdoms, Independence & Civics",
                subject = "History & Political Education",
                grade = "Senior 2",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Humanities Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    HISTORY & POLITICAL EDUCATION — EAST AFRICAN & CIVIC HERITAGE

                    1. PRE-COLONIAL GOVERNANCE IN UGANDA
                    Before European arrival, East African communities organized resilient political and economic systems:
                    • Centralized Kingdoms (Buganda, Bunyoro-Kitara, Ankole, Toro): Led by hereditary monarchs (e.g., Kabaka, Omukama) supported by councils such as Buganda's Lukiiko, county (Saza) and sub-county (Gombolola) chiefs, and vibrant trade in barkcloth, iron implements, and salt.
                    • Decentralized / Segmentary Societies (Iteso, Acholi, Karamojong, Bakiga): Governed through clan elders, age-sets, and consensus assemblies prioritizing communal harmony and cattle/land stewardship.

                    2. THE 1900 BUGANDA AGREEMENT & COLONIAL TRANSFORMATION
                    Signed between Sir Harry Johnston and Buganda regents (including Sir Apollo Kaggwa), the agreement:
                    • Introduced Mailo land tenure alongside Crown land.
                    • Established hut and gun taxes, prompting cash-crop cotton and coffee cultivation.
                    • Altered traditional administrative authority under British indirect rule.

                    3. ROAD TO INDEPENDENCE & CONSTITUTIONAL CIVICS
                    • Formation of political parties (UNC 1952, DP 1954, UPC 1960, KY 1961) accelerated nationalism.
                    • Uganda gained independence on 9 October 1962 under the constitutional framework.
                    • Civic Rights & Responsibilities under the 1995 Constitution of Uganda:
                      - Every citizen enjoys equality before the law, freedom of expression, and right to education.
                      - Civic duties include respecting national symbols (Flag, Coat of Arms, National Anthem), paying taxes honestly, defending the environment, and participating peacefully in democratic elections.

                    4. NAKASEKE HISTORICAL LEGACY
                    Nakaseke and the greater Luweero Triangle hold deep significance in Uganda's post-independence peace and reconstruction, reminding learners why rule of law and community unity matter.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_history_political_education",
                    title = "History & Civics: Uganda & East Africa",
                    subject = "History & Political Education",
                    grade = "Senior 2",
                    authorName = "BHSS Humanities Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_his_1",
                        quizId = "cbc_quiz_history_political_education",
                        questionText = "Which pre-colonial kingdom had the central legislative council known as the Lukiiko?",
                        optionA = "Bunyoro-Kitara",
                        optionB = "Buganda Kingdom",
                        optionC = "Karagwe Kingdom",
                        optionD = "Wanga Kingdom",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_his_2",
                        quizId = "cbc_quiz_history_political_education",
                        questionText = "On what exact date did Uganda attain political independence?",
                        optionA = "9 October 1962",
                        optionB = "12 December 1963",
                        optionC = "9 December 1961",
                        optionD = "26 January 1986",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_his_3",
                        quizId = "cbc_quiz_history_political_education",
                        questionText = "Which land tenure system was introduced alongside Crown Land by the 1900 Buganda Agreement?",
                        optionA = "Communal grazing tenure",
                        optionB = "Mailo land tenure",
                        optionC = "Feudal manor lease",
                        optionD = "Customary clan decree",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_his_4",
                        quizId = "cbc_quiz_history_political_education",
                        questionText = "Which of the following is an essential civic duty of a Ugandan secondary student?",
                        optionA = "Ignoring community sanitation",
                        optionB = "Respecting national symbols and obeying the Constitution",
                        optionC = "Avoiding public participation",
                        optionD = "Destroying school property",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_history_political_education",
                title = "Comparing Pre-Colonial Kingdoms & Clan Systems",
                subject = "History & Political Education",
                grade = "Senior 2",
                description = "Create a comparison table contrasting centralized Buganda governance with decentralized societies in Northern/Eastern Uganda, plus 4 constitutional duties of citizens.",
                dueDate = "Dec 01, 2026",
                postedByUser = "BHSS Humanities Dept"
            )
        ),

        // 7. GEOGRAPHY
        CbcSubjectPack(
            slug = "geography",
            subject = "Geography",
            resource = CloudStudyResource(
                id = "cbc_res_geography",
                title = "East African Relief, Climate & Map Reading",
                subject = "Geography",
                grade = "Senior 3",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Geography Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF GEOGRAPHY — EAST AFRICA & MAPWORK

                    1. PHYSIOGRAPHIC REGIONS & RIFT VALLEY FORMATION
                    East Africa's landscape reflects ancient faulting, vulcanicity, and warping:
                    • Western Rift Valley (Albertine Rift): Holds deep trench lakes such as Lake Albert, Lake Edward, and Lake Tanganyika. Formed by tensional/compressional forces creating block mountains like the Rwenzori horst.
                    • Eastern Rift Valley (Gregory Rift): Stretches through Kenya and Tanzania with volcanic peaks like Mt. Kilimanjaro, Mt. Kenya, and Mt. Elgon.
                    • Central Plateau Basin: Downwarping created shallow saucer Lake Victoria and Lake Kyoga.

                    2. CLIMATE & RAINFALL PATTERNS IN UGANDA
                    • Convectional Rainfall: Dominates Lake Victoria shores and Central Uganda (including Nakaseke's bimodal rainy seasons: March–May and September–November). Intense daytime heating causes warm moist air to rise, cool, condense into cumulonimbus clouds, and fall with thunder.
                    • Relief (Orographic) Rainfall: Occurs on windward slopes of Rwenzori and Elgon; leeward slopes remain drier rain-shadow zones (e.g., parts of Karamoja and Kasese plains).

                    3. TOPOGRAPHICAL MAP READING SKILLS (1:50,000)
                    • Grid References: Always read Eastings (horizontal axis) first, then Northings (vertical axis). Four-figure gives the 1 km² square; six-figure pinpoints an exact school, bridge, or borehole within 100 m.
                    • Contours & Landforms: Closely spaced contours indicate steep slopes/escarpments; widely spaced contours indicate gentle plains; concentric ovals with decreasing values inward show a crater or depression.
                    • Relief Drainage Patterns: Dendritic (tree-like branches on uniform rock), Radial (flowing outward from a volcanic dome like Mt. Elgon), Trellis (rectangular bends in folded/faulted terrain).

                    4. SUSTAINABLE ENVIRONMENTAL MANAGEMENT
                    Protecting Nakaseke wetlands and river valleys regulates seasonal floods, recharges ground boreholes, and safeguards biodiversity against brick-making and charcoal deforestation.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_geography",
                    title = "Geography: Mapwork, Relief & Climate",
                    subject = "Geography",
                    grade = "Senior 3",
                    authorName = "BHSS Geography Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_geo_1",
                        quizId = "cbc_quiz_geography",
                        questionText = "Which type of mountain is Mt. Rwenzori in Western Uganda?",
                        optionA = "Volcanic cone",
                        optionB = "Fold mountain",
                        optionC = "Block mountain (Horst)",
                        optionD = "Residual inselberg",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_geo_2",
                        quizId = "cbc_quiz_geography",
                        questionText = "When reading a six-figure map grid reference, which coordinates are stated first?",
                        optionA = "Northings",
                        optionB = "Eastings",
                        optionC = "Altitudes",
                        optionD = "Latitudes",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_geo_3",
                        quizId = "cbc_quiz_geography",
                        questionText = "Which drainage pattern develops outward from the summit of a volcanic mountain such as Mt. Elgon?",
                        optionA = "Dendritic",
                        optionB = "Trellis",
                        optionC = "Centripetal",
                        optionD = "Radial",
                        correctAnswer = "D"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_geo_4",
                        quizId = "cbc_quiz_geography",
                        questionText = "How was shallow Lake Victoria formed geologically?",
                        optionA = "Crustal downwarping of the central plateau",
                        optionB = "Glacial cirque erosion",
                        optionC = "River oxbow cut-off",
                        optionD = "Deep rift valley faulting",
                        correctAnswer = "A"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_geography",
                title = "Nakaseke Climate & Wetland Conservation Audit",
                subject = "Geography",
                grade = "Senior 3",
                description = "Explain why Nakaseke experiences two rainy peaks each year, sketch the formation of convectional rainfall, and propose 3 measures to protect local wetlands.",
                dueDate = "Dec 02, 2026",
                postedByUser = "BHSS Geography Dept"
            )
        ),

        // 8. CRE (Christian Religious Education)
        CbcSubjectPack(
            slug = "cre",
            subject = "CRE",
            resource = CloudStudyResource(
                id = "cbc_res_cre",
                title = "Christian Living, Worship, Justice & Stewardship",
                subject = "CRE",
                grade = "Senior 2",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Religious Education Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    CHRISTIAN RELIGIOUS EDUCATION (CRE) — CBC CORE VALUES

                    1. WORSHIP & SPIRITUAL GROWTH
                    Worship is expressing reverence, gratitude, and devotion to God both personally and corporately.
                    • Forms of Worship: Prayer, praise and hymnody, Scripture meditation, fasting, sacraments/ordinances, and acts of mercy.
                    • Jesus' Teaching on Prayer (Matthew 6): Prayer should be sincere rather than boastful; the Lord's Prayer models adoration, daily dependence, forgiveness, and moral guidance.
                    • African Traditional Heritage & Christianity: Both traditions value reverence for the Creator, community solidarity, moral accountability, and caring for elders, while Christian teaching roots salvation and reconciliation in Christ.

                    2. JUSTICE, PEACE & RECONCILIATION
                    • Biblical Justice (Amos 5:24, Micah 6:8): God calls believers to "act justly, love mercy, and walk humbly."
                    • True peace is not merely the absence of conflict; it requires fairness, truth-telling, forgiving offenders (Matthew 18:21-22), and defending the vulnerable such as orphans, widows, and refugees.
                    • School Application: Rejecting bullying, exam malpractice, tribalism, and gossip builds a peaceful Christian learning community at Blessed Hope S.S.

                    3. CHRISTIAN STEWARDSHIP OF WORK, WEALTH & CREATION
                    • Genesis 1–2 teaches that humanity was entrusted to care for and cultivate the earth responsibly ("stewardship"), not exploit it greedily.
                    • Work is honourable (2 Thessalonians 3:10); honesty, diligence, and punctuality honour God.
                    • Wealth should be earned ethically, shared generously with those in need, and balanced against greed or corruption.

                    4. FAMILY LIFE, RESPECT & SELF-DISCIPLINE
                    Healthy friendships and families depend on mutual respect, truthfulness, chastity, and selfless love (1 Corinthians 13).
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_cre",
                    title = "CRE CBC: Worship, Justice & Stewardship",
                    subject = "CRE",
                    grade = "Senior 2",
                    authorName = "BHSS Religious Education Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_cre_1",
                        quizId = "cbc_quiz_cre",
                        questionText = "According to Micah 6:8, what three pillars summarize what the Lord requires of believers?",
                        optionA = "Wealth, status, and power",
                        optionB = "Act justly, love mercy, and walk humbly with God",
                        optionC = "Isolate from community, fast daily, and avoid work",
                        optionD = "Build large monuments only",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_cre_2",
                        quizId = "cbc_quiz_cre",
                        questionText = "In Christian teaching, what does environmental stewardship mean?",
                        optionA = "Exploiting forests for maximum quick profit",
                        optionB = "Ignoring pollution because nature heals itself",
                        optionC = "Responsibly caring for and protecting God's creation",
                        optionD = "Clearing all wetlands for construction",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_cre_3",
                        quizId = "cbc_quiz_cre",
                        questionText = "Which action best reflects Jesus' teaching on sincere worship in Matthew 6?",
                        optionA = "Praying loudly on street corners to impress passers-by",
                        optionB = "Helping the needy quietly with humility and honesty",
                        optionC = "Memorizing prayers without forgiving peers",
                        optionD = "Boasting about weekly offerings",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_cre_4",
                        quizId = "cbc_quiz_cre",
                        questionText = "How does a Christian student demonstrate honesty and justice in school life?",
                        optionA = "Sharing leaked test answers with friends",
                        optionB = "Speaking up respectfully against bullying and doing own work",
                        optionC = "Blaming others when class duties fail",
                        optionD = "Skipping chapel or community service",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_cre",
                title = "Biblical Justice & Peacemaking Reflection",
                subject = "CRE",
                grade = "Senior 2",
                description = "Describe a conflict situation common in secondary schools and explain 4 practical steps to resolve it peacefully using Christian principles of forgiveness and justice.",
                dueDate = "Dec 02, 2026",
                postedByUser = "BHSS Religious Education Dept"
            )
        ),

        // 9. ENTREPRENEURSHIP
        CbcSubjectPack(
            slug = "entrepreneurship",
            subject = "Entrepreneurship",
            resource = CloudStudyResource(
                id = "cbc_res_entrepreneurship",
                title = "Business Planning, Bookkeeping & Marketing",
                subject = "Entrepreneurship",
                grade = "Senior 3",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Business & Entrepreneurship Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    ENTREPRENEURSHIP EDUCATION — VENTURE CREATION & FINANCE

                    1. ENTREPRENEURIAL MINDSET & OPPORTUNITY IDENTIFICATION
                    An entrepreneur spots unmet needs in a community, mobilizes resources creatively, takes calculated risks, and builds value.
                    Key Qualities: Innovation, persistence, financial discipline, customer empathy, and ethical integrity.
                    In Nakaseke District, viable student/youth enterprises include poultry feed mixing, solar phone charging kiosks, reusable sanitary kits, liquid soap production, and horticultural nurseries.

                    2. COMPONENTS OF A BANKABLE BUSINESS PLAN
                    1. Executive Summary: Clear mission, product/service, and capital required.
                    2. Market Analysis: Target customers, competitor strengths/weaknesses, pricing strategy.
                    3. Production / Operations Plan: Raw materials, machinery, quality standards, location.
                    4. Marketing Plan (The 4 Ps): Product, Price, Place (distribution), Promotion.
                    5. Financial Plan: Start-up budget, Cash Flow projection, Income Statement, and Break-Even analysis.

                    3. BASIC BOOKKEEPING & PROFIT CALCULATION
                    • Revenue (Sales) = Selling Price per Unit × Quantity Sold.
                    • Cost of Goods Sold (COGS) = Opening Stock + Purchases - Closing Stock.
                    • Gross Profit = Sales Revenue - COGS.
                    • Net Profit = Gross Profit - Operating Expenses (rent, transport, electricity, wages).
                    • Source Documents: Receipts (proof of cash received), Invoices (credit sales), Payment Vouchers, and Bank Deposit Slips.

                    Worked Example:
                    BHSS Student Baking Club spends UGX 80,000 on flour, sugar, and charcoal, plus UGX 15,000 on packaging & transport. They sell 250 mandazi/buns at UGX 500 each:
                    • Revenue = 250 × 500 = UGX 125,000.
                    • Gross Profit = 125,000 - 80,000 = UGX 45,000.
                    • Net Profit = 45,000 - 15,000 = UGX 30,000!

                    4. TAX COMPLIANCE & BUSINESS ETHICS
                    Paying fair URA/local council licenses, using accurate weighing scales, and protecting the environment earn long-term customer trust.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_entrepreneurship",
                    title = "Entrepreneurship: Planning & Accounts",
                    subject = "Entrepreneurship",
                    grade = "Senior 3",
                    authorName = "BHSS Business & Entrepreneurship Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_ent_1",
                        quizId = "cbc_quiz_entrepreneurship",
                        questionText = "Which combination represents the classic 4 Ps of a Marketing Mix?",
                        optionA = "Profit, People, Paper, Policy",
                        optionB = "Product, Price, Place, Promotion",
                        optionC = "Purchase, Production, Pay, Patent",
                        optionD = "Plan, Prepare, Present, Persist",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_ent_2",
                        quizId = "cbc_quiz_entrepreneurship",
                        questionText = "If a school enterprise earns UGX 200,000 in sales, spends UGX 120,000 on raw materials, and UGX 30,000 on rent/transport, what is its Net Profit?",
                        optionA = "UGX 80,000",
                        optionB = "UGX 170,000",
                        optionC = "UGX 50,000",
                        optionD = "UGX 150,000",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_ent_3",
                        quizId = "cbc_quiz_entrepreneurship",
                        questionText = "Which source document is issued when goods are sold to a customer on credit?",
                        optionA = "Cash receipt",
                        optionB = "Sales Invoice",
                        optionC = "Cheque leaf",
                        optionD = "Bank statement",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_ent_4",
                        quizId = "cbc_quiz_entrepreneurship",
                        questionText = "Why does an entrepreneur calculate the Break-Even Point?",
                        optionA = "To discover the sales volume where total revenue equals total costs (zero loss/profit)",
                        optionB = "To avoid keeping receipts",
                        optionC = "To maximize unnecessary expenses",
                        optionD = "To close the business early",
                        correctAnswer = "A"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_entrepreneurship",
                title = "Micro-Enterprise Budget & 4Ps Marketing Plan",
                subject = "Entrepreneurship",
                grade = "Senior 3",
                description = "Design a 1-page business plan for a student club project (e.g., liquid soap or poultry) with start-up costs, target customers in Nakaseke, and projected weekly profit.",
                dueDate = "Dec 03, 2026",
                postedByUser = "BHSS Entrepreneurship Dept"
            )
        ),

        // 10. AGRICULTURE
        CbcSubjectPack(
            slug = "agriculture",
            subject = "Agriculture",
            resource = CloudStudyResource(
                id = "cbc_res_agriculture",
                title = "Soil Fertility, Crop Husbandry & Dairy Farming",
                subject = "Agriculture",
                grade = "Senior 3",
                estimatedReadTime = "6 mins",
                authorName = "BHSS Agriculture Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF AGRICULTURE — CROP & LIVESTOCK PRODUCTION

                    1. SOIL COMPOSITION, pH & CONSERVATION
                    Productive soil comprises ~45% mineral particles, 25% soil air, 25% soil water, and 5% organic matter (humus + living microbes).
                    • Soil Texture: Proportion of sand, silt, and clay. Loam soil balances drainage and nutrient retention best for crops like maize, beans, coffee, and tomatoes.
                    • Maintaining Soil Fertility:
                      1. Crop Rotation: Alternating deep-rooted crops (cassava) with shallow legumes (groundnuts/beans) fixes atmospheric Nitrogen via Rhizobium bacteria and breaks pest cycles.
                      2. Mulching & Composting: Conserves soil moisture during dry spells, suppresses weeds, and adds organic humus.
                      3. Contour Ploughing & Grass Strips: Prevents sheet and gully erosion on sloping farmland.

                    2. VEGETABLE & COFFEE HUSBANDRY PRACTICES
                    • Nursery Bed Management: Prepare raised fine-tilth seedbeds, shade seedlings with dry grass, thin overcrowded plants, and "harden off" by gradually removing shade before transplanting in cool evening hours.
                    • Integrated Pest Management (IPM): Combines resistant varieties, clean weeding, biological predators, and targeted spraying only when pest thresholds are exceeded.

                    3. DAIRY & POULTRY MANAGEMENT IN NAKASEKE
                    Nakaseke is renowned for dairy cattle and smallholder mixed farming:
                    • Zero-Grazing Benefits: Controls tick-borne diseases (East Coast Fever), conserves pasture energy, makes manure collection easy for biogas/gardens, and boosts milk yields.
                    • Balanced Livestock Rations: Roughage (Napier/elephant grass, hay) + Concentrates (maize bran, cottonseed cake) + Mineral licks + Clean ad-libitum water.
                    • Signs of Heat (Oestrus) in Dairy Cows: Mounting herd-mates, clear mucus discharge, restlessness, and slight drop in milk—signalling optimal time for Artificial Insemination (AI).
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_agriculture",
                    title = "Agriculture: Soil, Crops & Livestock",
                    subject = "Agriculture",
                    grade = "Senior 3",
                    authorName = "BHSS Agriculture Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_agr_1",
                        quizId = "cbc_quiz_agriculture",
                        questionText = "Which beneficial bacteria in legume root nodules fix atmospheric nitrogen into nitrates?",
                        optionA = "Lactobacillus",
                        optionB = "Rhizobium",
                        optionC = "Salmonella",
                        optionD = "Streptococcus",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_agr_2",
                        quizId = "cbc_quiz_agriculture",
                        questionText = "Why are tomato seedlings gradually exposed to full sunlight in a nursery before transplanting ('hardening off')?",
                        optionA = "To kill all roots",
                        optionB = "To adapt seedlings to field heat and reduce transplanting shock",
                        optionC = "To attract aphids",
                        optionD = "To turn leaves yellow",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_agr_3",
                        quizId = "cbc_quiz_agriculture",
                        questionText = "Which tick-borne disease is a major threat to dairy cattle in Central Uganda if dipping/spraying is neglected?",
                        optionA = "East Coast Fever",
                        optionB = "Newcastle Disease",
                        optionC = "Leaf Rust",
                        optionD = "Blight",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_agr_4",
                        quizId = "cbc_quiz_agriculture",
                        questionText = "Which soil type holds the best balance of drainage, aeration, and nutrients for arable crops?",
                        optionA = "Pure coarse sand",
                        optionB = "Heavy waterlogged clay",
                        optionC = "Loam soil",
                        optionD = "Gravel",
                        correctAnswer = "C"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_agriculture",
                title = "4-Season Crop Rotation & Compost Plan",
                subject = "Agriculture",
                grade = "Senior 3",
                description = "Design a 4-plot crop rotation chart using Maize, Beans, Cabbage, and Sweet Potatoes for the BHSS school demonstration garden and justify the order.",
                dueDate = "Dec 04, 2026",
                postedByUser = "BHSS Agriculture Dept"
            )
        ),

        // 11. COMPUTER STUDIES
        CbcSubjectPack(
            slug = "computer_studies",
            subject = "Computer Studies",
            resource = CloudStudyResource(
                id = "cbc_res_computer_studies",
                title = "Hardware, Spreadsheets, Networks & Cyber Safety",
                subject = "Computer Studies",
                grade = "Senior 3",
                estimatedReadTime = "5 mins",
                authorName = "BHSS ICT & Innovation Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF COMPUTER STUDIES / ICT — CBC PRACTICAL THEORY

                    1. COMPUTER SYSTEM ARCHITECTURE (IPO CYCLE)
                    Every computing system follows Input → Processing → Output → Storage:
                    • Input Devices: Keyboard, mouse, barcode scanner, microphone, biometric fingerprint scanner.
                    • Central Processing Unit (CPU): Arithmetic Logic Unit (ALU) performs math/comparisons; Control Unit (CU) coordinates instruction fetch-decode-execute; Registers provide ultra-fast temporary storage.
                    • Memory Hierarchy:
                      - RAM (Volatile primary memory holding active apps).
                      - ROM (Non-volatile firmware holding boot BIOS/UEFI).
                      - Secondary Storage: SSD (fast flash memory) vs HDD (magnetic spinning platters).

                    2. SPREADSHEET FORMULAS & DATA ANALYSIS
                    Spreadsheets (LibreOffice Calc / Excel / Sheets) organize marksheets and school budgets in cells (e.g., B2:B40):
                    • Always begin formulas with '=':
                      - =SUM(B2:B10) adds values.
                      - =AVERAGE(B2:B10) computes the mean.
                      - =MAX(B2:B10) / =MIN(B2:B10) finds highest and lowest scores.
                      - =IF(C2>=50, "PASS", "REVISE") applies conditional grading logic!

                    3. NETWORKING, INTERNET & CYBERSECURITY
                    • LAN (Local Area Network) connects computers inside the BHSS computer lab via Ethernet or Wi-Fi; WAN connects branches across the globe via routers and fiber/mobile links.
                    • Web Protocols: HTTPS encrypts data in transit; DNS translates human domain names into numeric IP addresses.
                    • Digital Citizenship & Cyber Hygiene:
                      - Use strong unique passwords + Two-Factor Authentication (2FA).
                      - Verify suspicious links against phishing attacks.
                      - Maintain regular backups (3-2-1 rule) to protect academic records from ransomware.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_computer_studies",
                    title = "Computer Studies: CPU, Excel & Cyber Safety",
                    subject = "Computer Studies",
                    grade = "Senior 3",
                    authorName = "BHSS ICT & Innovation Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_ict_1",
                        quizId = "cbc_quiz_computer_studies",
                        questionText = "Which type of computer memory loses all unsaved data immediately when power goes off?",
                        optionA = "ROM",
                        optionB = "SSD Drive",
                        optionC = "RAM",
                        optionD = "Optical DVD",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_ict_2",
                        quizId = "cbc_quiz_computer_studies",
                        questionText = "Which spreadsheet formula displays 'PASS' if cell C2 is 65 or more, and 'TRY AGAIN' otherwise?",
                        optionA = "=SUM(C2>=65, PASS)",
                        optionB = "=IF(C2>=65, \"PASS\", \"TRY AGAIN\")",
                        optionC = "=AVERAGE(C2, 65)",
                        optionD = "=COUNTIF(C2, PASS)",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_ict_3",
                        quizId = "cbc_quiz_computer_studies",
                        questionText = "Which component inside the CPU executes mathematical calculations and logical comparisons?",
                        optionA = "Arithmetic Logic Unit (ALU)",
                        optionB = "Power Supply Unit",
                        optionC = "Network Interface Card",
                        optionD = "Printer Spooler",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_ict_4",
                        quizId = "cbc_quiz_computer_studies",
                        questionText = "What is the main security benefit of browsing websites with HTTPS rather than plain HTTP?",
                        optionA = "It doubles monitor brightness",
                        optionB = "It encrypts data sent between your device and the server",
                        optionC = "It deletes all viruses automatically",
                        optionD = "It increases battery capacity",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_computer_studies",
                title = "Student Marksheet Formulas & Password Audit",
                subject = "Computer Studies",
                grade = "Senior 3",
                description = "Write down exact spreadsheet formulas to compute Total, Average, Highest Score, and Grade ('Competent' if >= 60 else 'Developing') for 10 students across 4 subjects.",
                dueDate = "Dec 04, 2026",
                postedByUser = "BHSS ICT Dept"
            )
        ),

        // 12. ART AND DESIGN
        CbcSubjectPack(
            slug = "art_and_design",
            subject = "Art and Design",
            resource = CloudStudyResource(
                id = "cbc_res_art_and_design",
                title = "Elements of Design, Colour Theory & Craft Studio",
                subject = "Art and Design",
                grade = "Senior 2",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Fine Art & Design Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF ART AND DESIGN — VISUAL DESIGN & UGANDAN CRAFTS

                    1. ELEMENTS OF ART & VISUAL DESIGN
                    Every artwork or graphic composition (including school crests, posters, and murals) relies on 7 core elements:
                    • Line: Marks path, contour, rhythm, and emotion (bold straight lines convey authority; curved lines feel organic).
                    • Shape & Form: Shape is 2D enclosed space (geometric or organic); Form adds 3D volume (sphere, cube, cylinder) through shading.
                    • Value (Tone): Lightness to darkness using hatching, cross-hatching, stippling, or smooth blending to create depth.
                    • Texture: Surface quality—actual tactile texture (woven barkcloth, clay coils) or implied visual texture on paper.
                    • Space: Positive space (main subject) balanced harmoniously with negative space (background breathing room).

                    2. COLOUR THEORY & THE COLOUR WHEEL
                    • Primary Colours: Red, Yellow, Blue (cannot be mixed from other pigments).
                    • Secondary Colours: Orange (Red+Yellow), Green (Yellow+Blue), Violet/Purple (Blue+Red).
                    • Complementary Pairs: Opposite colours on the wheel (Red & Green, Blue & Orange, Yellow & Purple) create maximum vibrancy and contrast when placed beside one another.
                    • Warm vs Cool Colours: Reds/oranges/yellows advance visually and express warmth/energy; blues/greens/violets recede and evoke calm.

                    3. PRINCIPLES OF DESIGN
                    Balance (symmetrical, asymmetrical, radial), Contrast, Emphasis (focal point), Rhythm/Pattern, Proportion, and Unity.

                    4. LOCAL MATERIALS, TEXTILES & POTTERY IN UGANDA
                    • Barkcloth (Olubugo): Harvested sustainably from Mutuba fig trees, beaten with grooved wooden mallets (ensaamu), and decorated using natural plant dyes or block-printing.
                    • Ceramics / Pottery: Pinch, coil, and slab building using local Nakaseke clay, dried in shade to avoid cracking before kiln firing.
                    • Graphic Design Briefs: Effective posters use high-contrast typography, short readable hierarchy (Headline → Event Details → Call to Action), and clean margins.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_art_and_design",
                    title = "Art & Design: Colour, Elements & Crafts",
                    subject = "Art and Design",
                    grade = "Senior 2",
                    authorName = "BHSS Fine Art & Design Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_art_1",
                        quizId = "cbc_quiz_art_and_design",
                        questionText = "Which pair of colours are complementary (directly opposite on the traditional colour wheel)?",
                        optionA = "Red and Orange",
                        optionB = "Blue and Orange",
                        optionC = "Yellow and Green",
                        optionD = "Purple and Blue",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_art_2",
                        quizId = "cbc_quiz_art_and_design",
                        questionText = "Which shading technique uses closely spaced intersecting sets of parallel lines to show 3D form?",
                        optionA = "Cross-hatching",
                        optionB = "Pointillism",
                        optionC = "Silhouette",
                        optionD = "Calligraphy",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_art_3",
                        quizId = "cbc_quiz_art_and_design",
                        questionText = "From which indigenous Ugandan tree bark is traditional Olubugo (barkcloth) sustainably harvested?",
                        optionA = "Eucalyptus tree",
                        optionB = "Mutuba (Ficus natalensis) tree",
                        optionC = "Pine tree",
                        optionD = "Mvule timber",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_art_4",
                        quizId = "cbc_quiz_art_and_design",
                        questionText = "What design principle draws the viewer's eye first to the most important element of a poster?",
                        optionA = "Emphasis (Focal Point)",
                        optionB = "Monotony",
                        optionC = "Overcrowding",
                        optionD = "Randomness",
                        correctAnswer = "A"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_art_and_design",
                title = "School Environmental Poster & Value Scale",
                subject = "Art and Design",
                grade = "Senior 2",
                description = "Draw a 6-step tonal shading scale using hatching and stippling, then design a neat 2-colour poster promoting 'Keep BHSS Nakaseke Green' using complementary colours.",
                dueDate = "Dec 05, 2026",
                postedByUser = "BHSS Fine Art Dept"
            )
        ),

        // 13. LUGANDA
        CbcSubjectPack(
            slug = "luganda",
            subject = "Luganda",
            resource = CloudStudyResource(
                id = "cbc_res_luganda",
                title = "Empandiika y'Oluganda, Amannya n'Engero",
                subject = "Luganda",
                grade = "Senior 2",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Languages (Luganda) Dept",
                content = """
                    SSOMERO LYA BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    EKITONGOLE KY'OLUGANDA — EMPANDIIKA ENTUFU N'EBYOBUWANGWA

                    1. EMPANDIIKA ENTUFU EY'OLUGANDA (STANDARD ORTHOGRAPHY)
                    Okusobola okuwandiika Oluganda olutukuvu, omuyizi ateekwa okwekaliriza:
                    • Ennukuta Ezoogeza (Vowels): a, e, i, o, u — ziwandiikibwa emirundi ebiri nga zirimu eddoboozi eddwanvu (eky'okulabirako: "baaba", "ssomero", "amaaso", "ekitabo").
                    • Ennukuta Enzibu / Ezaabiri (Geminate Consonants): nga bb, cc, dd, ff, gg, jj, kk, mm, nn, ny, ng', pp, ss, tt, vv, zz (eky'okulabirako: "omuggya", "okugenda", "essomero", "okutta" vs "okuta").
                    • Enjawulo ya 'l' ne 'r': Oluvannyuma lwa 'e' ne 'i', tuwandiika 'r' (eky'okulabirako: ekirabo, emirimu, omulerembe); oluvannyuma lwa 'a', 'o', 'u', tuwandiika 'l' (eky'okulabirako: omulimu, okulima, okola).

                    2. AMATWALA G'AMANNYA MU LUGANDA (NOUN CLASSES)
                    Oluganda lirina ebitundu by'amannya ebimanyiddwa ng'amatuuliro (Noun Classes):
                    • Mu–Ba (Class 1/2 - Abantu): Omuyizi → Abayizi; Omusomesa → Abasomesa.
                    • Mu–Mi (Class 3/4 - Emiti n'ebintu): Omuti → Emiti; Omulimu → Emirimo/Emirimu.
                    • Ki–Bi (Class 7/8 - Ebintu): Ekitabo → Ebitabo; Ekibiina → Ebibiina.
                    • Ka–Bu (Class 12/13 - Obutono): Akantu → Obuntu; Akatabo → Obutabo.

                    3. EMPISA N'OKULAMUSA MU BUGANDA
                    • Okulamusa kwe kwagala n'okuwa abantu ekitiibwa:
                      - Ku makya: "Wasuze otya nno?" → "Bulungi!" (oba eri abakulu: "Wasuze otya ssebo/nnyabo?").
                      - Emisana: "Osiibye otya?" → "Bulungi."
                    • Engero z'Abaganda (Proverbs) zisomesa amagezi n'empisa:
                      - "Agali awamu ge galuma ennyama" (Unity is strength — obumu buleeta amaanyi).
                      - "Akwata empola atuuka wala" (Patience and steady effort lead to success).
                      - "Omwana omulungi asinga eby'obugagga" (Good character outlasts material wealth).

                    4. OKWEGEZAMU
                    Kyusa ebigambo bino mu bungi: Omuti, Ekitabo, Omusomesa, Akawuka.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_luganda",
                    title = "Luganda CBC: Empandiika n'Engero",
                    subject = "Luganda",
                    grade = "Senior 2",
                    authorName = "BHSS Languages (Luganda) Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_lug_1",
                        quizId = "cbc_quiz_luganda",
                        questionText = "Kigambo ki ekiraga obungi bw'ekigambo 'Ekitabo' mu Luganda olutuufu?",
                        optionA = "Amatabo",
                        optionB = "Ebitabo",
                        optionC = "Obutabo",
                        optionD = "Emmitabo",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_lug_2",
                        quizId = "cbc_quiz_luganda",
                        questionText = "Olugero 'Agali awamu ge galuma ennyama' lutusomesa ki?",
                        optionA = "Obulimba",
                        optionB = "Obumu n'okukolera awamu",
                        optionC = "Okulya ennyo",
                        optionD = "Obutayogera",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_lug_3",
                        quizId = "cbc_quiz_luganda",
                        questionText = "Mu mateeka g'empandiika y'Oluganda, ennukuta ki ewandiikibwa oluvannyuma lwa 'i' ne 'e'?",
                        optionA = "l",
                        optionB = "r",
                        optionC = "w",
                        optionD = "y",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_lug_4",
                        quizId = "cbc_quiz_luganda",
                        questionText = "Omuntu bw'akubuuza ku makya nti 'Wasuze otya nno?', oddamu otya mu ngeri ey'empisa?",
                        optionA = "Ndi ku ssomero",
                        optionB = "Bulungi ssebo/nnyabo",
                        optionC = "Nva mu kibuga",
                        optionD = "Sisobola",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_luganda",
                title = "Olugero n'Emboozi ku Bulamu bw'Essomero",
                subject = "Luganda",
                grade = "Senior 2",
                description = "Wandiika emboozi ennyimpi (ebigambo 150) mu Luganda olutuufu ng'onyonnyola omugaso gw'obulongoofu ku ssomero lya Blessed Hope S.S Nakaseke, era oteekemu engero bbiri.",
                dueDate = "Dec 05, 2026",
                postedByUser = "BHSS Luganda Dept"
            )
        ),

        // 14. KISWAHILI
        CbcSubjectPack(
            slug = "kiswahili",
            subject = "Kiswahili",
            resource = CloudStudyResource(
                id = "cbc_res_kiswahili",
                title = "Maamkizi, Ngeli za Nomino & Insha",
                subject = "Kiswahili",
                grade = "Senior 2",
                estimatedReadTime = "5 mins",
                authorName = "BHSS Kiswahili Dept",
                content = """
                    SHULE YA SEKONDARI YA BLESSED HOPE NAKASEKE
                    IDARA YA KISWAHILI — SARUFI, MAAMKIZI NA UFAHAMU

                    1. MAAMKIZI NA ADABU KATIKA JAMII
                    Maamkizi sahihi huonyesha heshima kwa walimu, wazazi, na wanafunzi wenzako:
                    • "Shikamoo!" (kwa mkubwa wako/mwalimu) → Jibu: "Marahaba!"
                    • "Habari za asubuhi / mchana / jioni?" → "Nzuri sana, asante."
                    • "Hujambo?" → "Sijambo." | "Hamjambo?" (wingi) → "Hatujambo."
                    • "Karibu shuleni!" → "Asante / Starehe."

                    2. NGELI ZA NOMINO (NOUN CLASSES) NA UMOJA/WINGI
                    Katika Kiswahili, kila nomino iko katika ngeli inayotawala viambishi vya vitenzi:
                    • Ngeli ya A–WA (Viumbe hai):
                      - Mwanafunzi anasoma → Wanafunzi wanasoma.
                      - Mwalimu anafundisha → Walimu wanafundisha.
                    • Ngeli ya KI–VI (Vitu):
                      - Kitabu kimepotea → Vitabu vimepotea.
                      - Kiti kimevunjika → Viti vimevunjika.
                    • Ngeli ya M–MI (Miti na vitu):
                      - Mti mrefu → Miti mirefu.
                      - Mlango umefungwa → Milango imefungwa.
                    • Ngeli ya U–ZI: Ubao → Mbao.

                    3. NYAKATI ZA VITENZI (VERB TENSES)
                    Muundo wa kitenzi: Kiambishi nafsi + Wakati + Shina:
                    • Wakati uliopita (-li-): Nilisoma jana.
                    • Wakati uliopo (-na-): Ninasoma sasa.
                    • Wakati ujao (-ta-): Nitasoma kesho.
                    • Hali timilifu (-me-): Nimesoma tayari.

                    4. METHALI ZA KISWAHILI
                    • "Haraka haraka haina baraka" — Kufanya kazi kwa utulivu huleta mafanikio.
                    • "Umoja ni nguvu, utengano ni udhaifu" — Ushirikiano hushinda changamoto.
                    • "Elimu ni ufunguo wa maisha" — Maarifa hufungua fursa nyingi.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_kiswahili",
                    title = "Kiswahili CBC: Maamkizi, Ngeli & Nyakati",
                    subject = "Kiswahili",
                    grade = "Senior 2",
                    authorName = "BHSS Kiswahili Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_kis_1",
                        quizId = "cbc_quiz_kiswahili",
                        questionText = "Jibu sahihi kwa maamkizi ya heshima 'Shikamoo' ni lipi?",
                        optionA = "Sijambo",
                        optionB = "Marahaba",
                        optionC = "Hatujambo",
                        optionD = "Kwaheri",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_kis_2",
                        quizId = "cbc_quiz_kiswahili",
                        questionText = "Wingi wa sentensi 'Kitabu kimepotea' ni upi?",
                        optionA = "Kitabu vimepotea",
                        optionB = "Vitabu kimepotea",
                        optionC = "Vitabu vimepotea",
                        optionD = "Makitabu imepotea",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_kis_3",
                        quizId = "cbc_quiz_kiswahili",
                        questionText = "Katika neno 'Wanasoma', kiambishi '-na-' kinaonyesha wakati gani?",
                        optionA = "Wakati uliopita",
                        optionB = "Wakati ujao",
                        optionC = "Wakati uliopo",
                        optionD = "Wakati wa masharti",
                        correctAnswer = "C"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_kis_4",
                        quizId = "cbc_quiz_kiswahili",
                        questionText = "Kamilisha methali hii: 'Umoja ni nguvu, utengano ni...'",
                        optionA = "furaha",
                        optionB = "udhaifu",
                        optionC = "baraka",
                        optionD = "elimu",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_kiswahili",
                title = "Mazungumzo Shuleni & Ngeli za KI-VI",
                subject = "Kiswahili",
                grade = "Senior 2",
                description = "Andika mazungumzo mafupi (mistari 10) kati ya Mwanafunzi na Mwalimu kuhusu usafi wa mazingira, kisha badilisha sentensi 5 za ngeli ya KI-VI kwenda wingi.",
                dueDate = "Dec 06, 2026",
                postedByUser = "BHSS Kiswahili Dept"
            )
        ),

        // 15. PHYSICAL EDUCATION
        CbcSubjectPack(
            slug = "physical_education",
            subject = "Physical Education",
            resource = CloudStudyResource(
                id = "cbc_res_physical_education",
                title = "Fitness Components, Athletics & First Aid (RICE)",
                subject = "Physical Education",
                grade = "Senior 1",
                estimatedReadTime = "4 mins",
                authorName = "BHSS Sports & Wellness Dept",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    PHYSICAL EDUCATION & SPORTS SCIENCE — FITNESS & INJURY CARE

                    1. COMPONENTS OF PHYSICAL FITNESS
                    Health-Related Fitness:
                    • Cardiovascular Endurance: Heart and lungs supplying oxygen during sustained running or football.
                    • Muscular Strength & Endurance: Lifting, push-ups, and core stability without rapid fatigue.
                    • Flexibility: Full range of motion around joints, improved through dynamic warm-ups and static cool-down stretches.

                    Skill-Related Fitness:
                    Agility (changing direction swiftly in netball/football), Balance, Coordination, Power, Reaction Time, and Speed.

                    2. WARM-UP, COOL-DOWN & ATHLETICS RULES
                    • Always begin training with 8–10 minutes of light jogging and dynamic mobility drills to raise muscle temperature and prevent sprains or pulled hamstrings.
                    • Relay Racing (4×100m): Baton handovers must occur strictly inside the 20-metre exchange zone; dropping or throwing the baton risks disqualification.

                    3. SPORTS FIRST AID — THE R.I.C.E. PROTOCOL
                    For acute soft-tissue sprains or strains on the Nakaseke pitch:
                    • R — Rest: Stop play immediately to protect the injured ankle or knee.
                    • I — Ice: Apply a wrapped cold compress for 15–20 minutes every 2 hours to reduce swelling.
                    • C — Compression: Wrap snugly (not too tight!) with an elastic crepe bandage.
                    • E — Elevation: Raise the limb above heart level while resting, and refer severe injuries to the school nurse.
                """.trimIndent()
            ),
            quizPack = CbcQuizPack(
                quiz = CloudQuiz(
                    id = "cbc_quiz_physical_education",
                    title = "PE CBC: Fitness, Relays & First Aid",
                    subject = "Physical Education",
                    grade = "Senior 1",
                    authorName = "BHSS Sports & Wellness Dept",
                    questionCount = 4L
                ),
                questions = listOf(
                    CloudQuizQuestion(
                        id = "cbc_q_pe_1",
                        quizId = "cbc_quiz_physical_education",
                        questionText = "In sports first aid, what does the letter 'E' stand for in the R.I.C.E. protocol?",
                        optionA = "Exercise",
                        optionB = "Elevation",
                        optionC = "Energy",
                        optionD = "Endurance",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_pe_2",
                        quizId = "cbc_quiz_physical_education",
                        questionText = "Which fitness component enables a netball player to change body direction rapidly without losing balance?",
                        optionA = "Agility",
                        optionB = "Static flexibility",
                        optionC = "Resting heart rate",
                        optionD = "Body mass",
                        correctAnswer = "A"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_pe_3",
                        quizId = "cbc_quiz_physical_education",
                        questionText = "Why is a dynamic warm-up essential before sprinting or football matches?",
                        optionA = "To exhaust muscles early",
                        optionB = "To raise muscle temperature and prevent strains/sprains",
                        optionC = "To slow reaction time",
                        optionD = "To replace hydration",
                        correctAnswer = "B"
                    ),
                    CloudQuizQuestion(
                        id = "cbc_q_pe_4",
                        quizId = "cbc_quiz_physical_education",
                        questionText = "What happens in a 4×100m relay race if a team passes the baton outside the designated exchange zone?",
                        optionA = "Extra bonus points",
                        optionB = "The team faces disqualification",
                        optionC = "The race restarts for all lanes",
                        optionD = "Time is halved",
                        correctAnswer = "B"
                    )
                )
            ),
            homework = CloudHomework(
                id = "cbc_hw_physical_education",
                title = "Personal Weekly Fitness & Hydration Log",
                subject = "Physical Education",
                grade = "Senior 1",
                description = "Design a 5-day morning warm-up and fitness circuit suitable for school dorm/compound practice, and summarize when to apply R.I.C.E. vs seeking clinic care.",
                dueDate = "Dec 06, 2026",
                postedByUser = "BHSS Sports Dept"
            )
        )
    )

    val allResources: List<CloudStudyResource> by lazy { subjectPacks.map { it.resource } }
    val allQuizzes: List<CloudQuiz> by lazy { subjectPacks.map { it.quizPack.quiz } }
    val allHomeworks: List<CloudHomework> by lazy { subjectPacks.map { it.homework } }

    fun getQuestionsForBundledQuiz(quizId: String): List<CloudQuizQuestion>? =
        subjectPacks.firstOrNull { it.quizPack.quiz.id == quizId }?.quizPack?.questions
}
