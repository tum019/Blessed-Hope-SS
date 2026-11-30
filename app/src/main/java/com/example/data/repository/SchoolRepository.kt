package com.example.data.repository

import com.example.data.database.SchoolDatabase
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull

class SchoolRepository(private val database: SchoolDatabase) {

    private val studyResourceDao = database.studyResourceDao()
    private val quizDao = database.quizDao()
    private val quizAttemptDao = database.quizAttemptDao()
    private val homeworkDao = database.homeworkDao()
    private val parentAlertDao = database.parentAlertDao()
    private val classMessageDao = database.classMessageDao()
    private val galleryDao = database.galleryDao()

    // Study Resources & Offline reading
    fun getAllResources(): Flow<List<StudyResource>> = studyResourceDao.getAllResources()
    fun getResourcesForGrade(grade: String): Flow<List<StudyResource>> = studyResourceDao.getResourcesForGrade(grade)
    suspend fun insertResource(resource: StudyResource) = studyResourceDao.insertResource(resource)
    suspend fun updateDownloadStatus(id: Int, isDownloaded: Boolean) = studyResourceDao.updateDownloadStatus(id, isDownloaded)

    // Quizzes & Homework
    fun getAllQuizzes(): Flow<List<Quiz>> = quizDao.getAllQuizzes()
    fun getQuizzesForGrade(grade: String): Flow<List<Quiz>> = quizDao.getQuizzesForGrade(grade)
    fun getQuestionsForQuiz(quizId: Int): Flow<List<QuizQuestion>> = quizDao.getQuestionsForQuiz(quizId)
    suspend fun getQuestionsForQuizDirect(quizId: Int): List<QuizQuestion> = quizDao.getQuestionsForQuizDirect(quizId)

    suspend fun createQuiz(quiz: Quiz, questions: List<QuizQuestion>) {
        val quizId = quizDao.insertQuiz(quiz).toInt()
        for (q in questions) {
            quizDao.insertQuestion(q.copy(quizId = quizId))
        }
    }

    suspend fun updateQuiz(quiz: Quiz, questions: List<QuizQuestion>) {
        quizDao.updateQuiz(quiz)
        quizDao.deleteQuestionsForQuiz(quiz.id)
        for (q in questions) {
            quizDao.insertQuestion(q.copy(quizId = quiz.id))
        }
    }

    suspend fun deleteQuiz(quiz: Quiz) {
        quizDao.deleteQuiz(quiz)
        quizDao.deleteQuestionsForQuiz(quiz.id)
    }

    // Performance tracking
    fun getAllAttempts(): Flow<List<QuizAttempt>> = quizAttemptDao.getAllAttempts()
    fun getAttemptsForStudent(studentName: String): Flow<List<QuizAttempt>> = quizAttemptDao.getAttemptsForStudent(studentName)
    suspend fun insertAttempt(attempt: QuizAttempt) = quizAttemptDao.insertAttempt(attempt)

    // Homework alerts
    fun getAllHomeworks(): Flow<List<Homework>> = homeworkDao.getAllHomeworks()
    fun getHomeworksForGrade(grade: String): Flow<List<Homework>> = homeworkDao.getHomeworksForGrade(grade)
    suspend fun insertHomework(homework: Homework) = homeworkDao.insertHomework(homework)

    // Parent Alerts
    fun getAllAlerts(): Flow<List<ParentAlert>> = parentAlertDao.getAllAlerts()
    suspend fun insertAlert(alert: ParentAlert) = parentAlertDao.insertAlert(alert)

    // Class Message classrooms
    fun getMessagesForClass(subject: String, grade: String): Flow<List<ClassMessage>> = classMessageDao.getMessagesForClass(subject, grade)
    suspend fun insertMessage(message: ClassMessage) = classMessageDao.insertMessage(message)

    // Gallery
    fun getAllGalleryMedia(): Flow<List<GalleryMedia>> = galleryDao.getAllMedia()
    suspend fun insertGalleryMedia(media: GalleryMedia) = galleryDao.insertMedia(media)
    suspend fun deleteGalleryMedia(media: GalleryMedia) = galleryDao.deleteMedia(media)

    // Prepopulate the Database with real curriculum for Blessed Hope S.S Nakaseke
    suspend fun prepopulateIfEmpty() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val currentResources = studyResourceDao.getAllResources().firstOrNull() ?: emptyList()
        if (currentResources.isEmpty()) {
            // 1. Insert offline study materials
            val s4Physics = StudyResource(
                title = "Electricity and Electronic Logic Gates",
                subject = "Physics",
                grade = "Senior 4",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPT OF NATURAL SCIENCES - SENIOR 4 PHYSICS NOTES
                    
                    TOPIC: ELECTRONICS & INDUSTRIAL LOGIC GATES
                    
                    1. THERMIONIC EMISSION:
                    The process by which electrons are emitted from a metal surface due to the application of heat. It is used in cathode-ray oscilloscopes (CRO) and TV tubes. When a filament is heated, its outer electrons gain kinetic energy and escape.
                    
                    2. CATHODE RAYS:
                    These are streams of fast-moving electrons traveling from the cathode to the anode under critical thermal vacuum conditions.
                    - Properties:
                      * Travel in straight lines.
                      * Carry a negative charge (deflected by electric and magnetic fields).
                      * Cause certain minerals/screens to fluoresce.
                      * Possess kinetic energy.
                      
                    3. SEMICONDUTORS:
                    Materials whose electrical conductivity lies between conductors (like copper) and insulators (like plastic or wood).
                    - Intrinsic Semiconductors: Pure semiconductors such as Germanium and Silicon.
                    - Extrinsic Semiconductors: Modified semiconductors doped with Group III or V elements to increase conductivity.
                      * N-Type: Doped with Pentavalent impurities (e.g., Phosphorus/Arsenic). Majority charge carriers are free electrons.
                      * P-Type: Doped with Trivalent impurities (e.g., Boron/Indium). Majority charge carriers are positive holes.
                      
                    4. DIODES:
                    A p-n junction that allows electric current to flow in one direction only (Forward Biased). Rectifiers convert AC to DC.
                    
                    5. DIGITAL ELECTRONICS AND LOGIC GATES:
                    Digital circuits operate using binary signals: 0 (Low / Off) and 1 (High / On).
                    - AND Gate: Output is high (1) only if ALL inputs are high (1). Boolean: Y = A • B.
                    - OR Gate: Output is high (1) if ANY input is high (1). Boolean: Y = A + B.
                    - NOT Gate: Inverts the input. Boolean: Y = A'.
                    - NAND Gate: Inverting AND. Output is low only if all inputs are high. Boolean: Y = (A • B)'.
                    - NOR Gate: Inverting OR. Output is high only if all inputs are low (0). Boolean: Y = (A + B)'.
                    
                    EXERCISE & REVISION QUESTIONS:
                    i) State two applications of thermionic emission in daily life.
                    ii) Distinguish between P-type and N-type semiconductors.
                    iii) Draw the truth table and electrical circuit equivalent of a standard 2-input NOR gate.
                    
                    -- END OF MATERIAL --
                    Blessed Hope SS S.4 physics handbook. Nakaseke, Uganda.
                """.trimIndent(),
                isDownloaded = true,
                estimatedReadTime = "12 mins"
            )

            val s4Maths = StudyResource(
                title = "Quadratic Graphs and Column Vectors",
                subject = "Mathematics",
                grade = "Senior 4",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    DEPARTMENT OF PHYSICAL MATHEMATICS - S.4 HANDBOOK
                    
                    TOPIC: QUADRATIC CURVES AND VECTOR ANALYSIS
                    
                    1. QUADRATIC EQUATIONS:
                    A quadratic equation is of the degree 2, in the standard form:
                    Ax² + Bx + C = 0
                    
                    Methods of Solving:
                    - Factorization method.
                    - Completing the Square.
                    - Quadratic Formula: x = [ -B ± √(B² - 4AC) ] / 2A.
                      The term (B² - 4AC) is called the Discriminant (D).
                      * If D > 0: Two real, distinct roots.
                      * If D = 0: One real repeated root.
                      * If D < 0: Imaginary/Complex roots.
                      
                    2. CURVE PLOTTING:
                    The graph of a quadratic equation forms a parabola.
                    - If A > 0: The parabola opens upwards (minimum turning point).
                    - If A < 0: The parabola opens downwards (maximum turning point).
                    
                    3. COLUMN VECTORS:
                    A vector represents magnitude and direction, written in coordinate format as a column matrix:
                    v = ( x )
                        ( y )
                    Where 'x' is the horizontal displacement and 'y' is the vertical displacement in the cartesian grid.
                    
                    - Vector Addition:
                      v1 + v2 = (x1 + x2)
                               (y1 + y2)
                    - Vector Magnitude (Length):
                      |v| = √(x² + y²)
                      
                    PRACTICE CASE:
                    A motor boat sets off from Nakaseke port with velocity vector (3, 4) km/h. If wind pushes the boat with velocity vector (-1, 2) km/h, find the resultant velocity vector of the boat and compute its final speed (magnitude).
                """.trimIndent(),
                isDownloaded = false,
                estimatedReadTime = "15 mins"
            )

            val s1Bio = StudyResource(
                title = "Cell Anatomy and Classification of Organisms",
                subject = "Biology",
                grade = "Senior 1",
                content = """
                    BLESSED HOPE S.S NAKASEKE
                    DEPT OF LIFE SCIENCES - SENIOR 1 GENERAL BIOLOGY
                    
                    TOPIC: CELL THEORY AND SPECIES CLASSIFICATION
                    
                    1. WHAT IS BIOLOGY?
                    The study of living organisms. It is derived from Greek words: 'Bios' meaning life and 'Logos' meaning study.
                    
                    2. THE CELL:
                    The cell is the basic functional and structural unit of life.
                    All living things are made of cells (Cell Theory, formulated by Schleiden and Schwann in 1839).
                    
                    - Animal Cell vs. Plant Cell:
                      * Plant cells possess a rigid outer cell wall made of cellulose, chloroplasts for food synthesis (photosynthesis), and a large central vacuole.
                      * Animal cells lack cell walls and chloroplasts, and contain only small, scattered vacuoles. They possess irregular shapes.
                      
                    3. CLASSIFICATION OF ORGANISMS:
                    Grouping living organisms according to their shared ancestral and physical characteristics.
                    The Swedish botanist Carl Linnaeus introduced Binomial Nomenclature (scientific naming in Genus and species format, e.g., Homo sapiens, Hibiscus rosa-sinensis).
                    
                    The 5 Kingdoms of Living Things:
                    i) Monera (Bacteria) - Unicellular, prokaryotic.
                    ii) Protista (Amoeba, Paramecium) - Unicellular, eukaryotic.
                    iii) Fungi (Mushrooms, Yeast) - Heterotrophic feed by absorption.
                    iv) Plantae (Maize, Beans, Acacia) - Multicellular autotrophic (photosynthetic).
                    v) Animalia (Insects, Fish, Lizards, Humans) - Multicellular heterotrophic organisms of locomotive capability.
                    
                    WORK SHEET:
                    1. List the functions of the Nucleus, Cell Membrane, and Chloroplasts.
                    2. State four characteristics that differ organisms in Kingom Animalia from Kingom Plantae.
                """.trimIndent(),
                isDownloaded = true,
                estimatedReadTime = "8 mins"
            )

            val s6Chem = StudyResource(
                title = "Volumetric Analysis and Soles",
                subject = "Chemistry",
                grade = "Senior 6",
                content = """
                    BLESSED HOPE SECONDARY SCHOOL NAKASEKE
                    A-LEVEL PRACTICAL CHEMISTRY REFERENCE MODULE
                    
                    TOPIC: TITRIMETRIC / VOLUMETRIC ANALYSIS
                    
                    Volumetric analysis involves finding the concentration of an unknown solution by reacting it with a solution of known concentration (a standard solution).
                    
                    ACID-BASE TITRATION TERMS:
                    - Titrant: The solution filled in the Burette.
                    - Analyte: The solution measured with a pipette and held in the conical flask.
                    - Indicator: A chemical compound that changes color when the reaction reaches its completion point (End Point).
                    
                    COMMON INDICATORS:
                    - Methyl Orange: Yellow in base, Pink in acid. pH range: 3.1 - 4.4. Accurate for Strong Acid vs Weak Base.
                    - Phenolphthalein: Pink in base, Colorless in acid. pH range: 8.3 - 10.0. Accurate for Strong Base vs Weak Acid.
                    
                    CONCENTRATION UNITS:
                    - Molarity (M): Moles of solute per Litre of solution (mol/dm³).
                    - Mass Concentration: Grams of solute per Litre of solution (g/dm³).
                    - Formula: Mass Concentration = Molarity × Molar Mass.
                """.trimIndent(),
                isDownloaded = false,
                estimatedReadTime = "14 mins"
            )

            insertResource(s4Physics)
            insertResource(s4Maths)
            insertResource(s1Bio)
            insertResource(s6Chem)

            // 2. Insert offline-ready interactive Quizzes
            val quiz1Id = quizDao.insertQuiz(Quiz(
                title = "Senior 4 Physics: Electronics Mastery Checkup",
                subject = "Physics",
                grade = "Senior 4"
            )).toInt()

            val q1Questions = listOf(
                QuizQuestion(
                    quizId = quiz1Id,
                    questionText = "What is the process of electron emission from a heated metal filament called?",
                    optionA = "Photoelectric effect",
                    optionB = "Thermionic emission",
                    optionC = "Nuclear fission",
                    optionD = "Electrochemical reaction",
                    correctAnswer = "B"
                ),
                QuizQuestion(
                    quizId = quiz1Id,
                    questionText = "Which type of extrinsic semiconductor is created by doping high-purity Silicon with Boron (a Group III element)?",
                    optionA = "P-Type semiconductor",
                    optionB = "N-Type semiconductor",
                    optionC = "Metallic conductor",
                    optionD = "Perfect Insulator",
                    correctAnswer = "A"
                ),
                QuizQuestion(
                    quizId = quiz1Id,
                    questionText = "What logic gate produces a binary output of '0' if and only if all of its inputs are binary '1'?",
                    optionA = "OR Gate",
                    optionB = "AND Gate",
                    optionC = "NAND Gate",
                    optionD = "NOT Gate",
                    correctAnswer = "C"
                )
            )
            for (q in q1Questions) quizDao.insertQuestion(q)

            val quiz2Id = quizDao.insertQuiz(Quiz(
                title = "Senior 1 Biology: Kingdom Classification & Organisms",
                subject = "Biology",
                grade = "Senior 1"
            )).toInt()

            val q2Questions = listOf(
                QuizQuestion(
                    quizId = quiz2Id,
                    questionText = "Who formulated the Binomial Nomenclature system for scientific naming?",
                    optionA = "Charles Darwin",
                    optionB = "Gregor Mendel",
                    optionC = "Carl Linnaeus",
                    optionD = "Louis Pasteur",
                    correctAnswer = "C"
                ),
                QuizQuestion(
                    quizId = quiz2Id,
                    questionText = "Which structure is present in a plant cell but completely absent in an animal cell?",
                    optionA = "Mitochondria",
                    optionB = "Nucleus",
                    optionC = "Cell wall from cellulose",
                    optionD = "Cytoplasm",
                    correctAnswer = "C"
                ),
                QuizQuestion(
                    quizId = quiz2Id,
                    questionText = "Amoeba and Paramecium belong to which of the five biological kingdoms?",
                    optionA = "Monera",
                    optionB = "Protista",
                    optionC = "Fungi",
                    optionD = "Animalia",
                    correctAnswer = "B"
                )
            )
            for (q in q2Questions) quizDao.insertQuestion(q)

            // 3. Prepopulate Homework assignments
            homeworkDao.insertHomework(Homework(
                title = "Logic Gates Truth Tables Drawing",
                subject = "Physics",
                grade = "Senior 4",
                description = "Draw full electrical circuits and 3-input truth tables for AND, NAND, and NOR Gates. Take schematic care. Submit in hard copy to lab assistant.",
                dueDate = "May 27, 2026",
                postedByUser = "Teacher Robert Ssemuwkemba"
            ))

            homeworkDao.insertHomework(Homework(
                title = "Linnaeus Binomial Classification Essay",
                subject = "Biology",
                grade = "Senior 1",
                description = "Write a readable 300-word essay about the importance of scientific naming. List the genus and species of 10 local Ugandan crops.",
                dueDate = "May 29, 2026",
                postedByUser = "Teacher Mary Namayanja"
            ))

            // 4. Prepopulate Parent Alerts
            parentAlertDao.insertAlert(ParentAlert(
                studentName = "Kizito Denis",
                parentPhone = "+256 701 542421",
                alertType = "EXAM SCHEDULE",
                message = "The Senior 4 Mock Exams of Blessed Hope SS begin on June 2, 2026. Please ensure school dues are fully cleared and check students files."
            ))

            parentAlertDao.insertAlert(ParentAlert(
                studentName = "Namaganda Gertrude",
                parentPhone = "+256 752 984511",
                alertType = "ATTENDANCE ALERT",
                message = "Namaganda Gertrude was recorded absent from the chemistry mock laboratory practice on May 22, 2026. Academic monitoring team is coordinating."
            ))

            parentAlertDao.insertAlert(ParentAlert(
                studentName = "Nsubuga Derrick",
                parentPhone = "+256 772 321151",
                alertType = "HOMEWORK STATUS",
                message = "Nsubuga Derrick successfully completed and scored an excellent A on S.4 Maths Vector assignments on May 18, 2026."
            ))

            // 5. Prepopulate initial Classroom Messages
            classMessageDao.insertMessage(ClassMessage(
                subject = "Physics",
                grade = "Senior 4",
                senderName = "Teacher Robert Ssemuwkemba",
                senderRole = "Teacher",
                messageText = "Hello Class, welcome to the Senior 4 Physics Classroom! I have uploaded the Electronic study materials here. Don't forget that Mock Practical Exams are around the corner. If you have any questions on logic gates, feel free to submit them here!"
            ))

            classMessageDao.insertMessage(ClassMessage(
                subject = "Physics",
                grade = "Senior 4",
                senderName = "Mutyaba John",
                senderRole = "Learner",
                messageText = "Thanks teacher, the material is extremely clear! Can we download the logic gates truth tables for offline studies?"
            ))

            classMessageDao.insertMessage(ClassMessage(
                subject = "Physics",
                grade = "Senior 4",
                senderName = "Teacher Robert Ssemuwkemba",
                senderRole = "Teacher",
                messageText = "Yes, John! Click the download icon beside the chapter inside your student dashboard. It will change state to cached and remain fully available offline."
            ))

            // 6. Prepopulate Gallery
            galleryDao.insertMedia(GalleryMedia(
                imageUrl = "https://images.unsplash.com/photo-1546410531-bb4caa6b424d?q=80&w=600",
                description = "The newly commissioned Blessed Hope Science Laboratory wing.",
                uploadedBy = "Admin Office"
            ))
            galleryDao.insertMedia(GalleryMedia(
                imageUrl = "https://images.unsplash.com/photo-1523050353066-1034d27e7277?q=80&w=600",
                description = "Students from S.4 and S.6 during the Nakaseke regional athletics finals.",
                uploadedBy = "Sports Dept"
            ))
            galleryDao.insertMedia(GalleryMedia(
                imageUrl = "https://images.unsplash.com/photo-1497633762265-9d179a990aa6?q=80&w=600",
                description = "Our well-stocked school library providing offline reading resources.",
                uploadedBy = "Library Admin"
            ))
        }
    }
}
