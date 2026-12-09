package software.rdd.apexperformance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.model.Appointment
import software.rdd.apexperformance.model.AppointmentStatus
import software.rdd.apexperformance.model.BusinessStatus
import software.rdd.apexperformance.model.ChatAttachment
import software.rdd.apexperformance.model.ChatConversation
import software.rdd.apexperformance.model.ChatMessage
import software.rdd.apexperformance.model.ChatParticipant
import software.rdd.apexperformance.model.Client
import software.rdd.apexperformance.model.ClientPlan
import software.rdd.apexperformance.model.LocalizedText
import software.rdd.apexperformance.model.MyAppointmentRequest
import software.rdd.apexperformance.model.Profile
import software.rdd.apexperformance.model.SentAppointmentRequest
import software.rdd.apexperformance.model.TimeSlot
import software.rdd.apexperformance.model.Workout
import software.rdd.apexperformance.model.WorkoutCategory
import software.rdd.apexperformance.model.WorkoutLibraryAccess
import software.rdd.apexperformance.model.WorkoutType
import software.rdd.apexperformance.model.isMobilityOrStretching
import software.rdd.apexperformance.model.measurementWheel
import java.time.Duration
import java.time.Instant

// Rules of the API models that screens rely on (invented demo values only).
class ModelRulesTest {

    private fun type(hr: String, en: String) =
        WorkoutType(id = "type-$en", name = LocalizedText(mapOf("HR" to hr, "EN" to en)))

    private val mobility = type("Mobilnost", "Mobility")
    private val stretching = type("Istezanje", "Stretching")
    private val strength = type("Snaga", "Strength")

    private fun workout(vararg types: WorkoutType, category: String? = null) = Workout(
        id = "w",
        name = LocalizedText(mapOf("HR" to "Čučanj s utegom", "EN" to "Barbell squat")),
        description = LocalizedText(mapOf("HR" to "Leđa ravna", "EN" to "Keep the back straight")),
        workoutTypes = types.toList(),
        category = category
    )

    // MARK: - Workout library by plan

    @Test
    fun theClientsPlanDecidesWhichWorkoutsTheLibraryShows() {
        assertEquals(WorkoutLibraryAccess.MOBILITY_AND_STRETCHING, WorkoutLibraryAccess.from("PrivateCoaching"))
        assertEquals(WorkoutLibraryAccess.ALL, WorkoutLibraryAccess.from("OnlineCoaching"))
        assertEquals(WorkoutLibraryAccess.NONE, WorkoutLibraryAccess.from("Membership"))
        assertEquals(WorkoutLibraryAccess.NONE, WorkoutLibraryAccess.from(null))
        assertEquals(WorkoutLibraryAccess.NONE, WorkoutLibraryAccess.from("SomethingNew"))
    }

    @Test
    fun privateCoachingSeesOnlyMobilityAndStretching() {
        val access = WorkoutLibraryAccess.MOBILITY_AND_STRETCHING

        assertTrue(access.allows(workout(mobility)))
        assertTrue(access.allows(workout(strength, stretching)))
        assertFalse(access.allows(workout(strength)))
        assertFalse(access.allows(workout()))
    }

    @Test
    fun onlineCoachingSeesEverythingAndMembershipNothing() {
        assertTrue(WorkoutLibraryAccess.ALL.allows(workout(strength)))
        assertFalse(WorkoutLibraryAccess.NONE.allows(workout(mobility)))
    }

    @Test
    fun mobilityIsFoundInAnyLanguageOfTheTypeName() {
        assertTrue(type("Fleksibilnost", "Flexibility").isMobilityOrStretching)
        assertTrue(WorkoutType("t", LocalizedText(mapOf("IT" to "Allungamento"))).isMobilityOrStretching)
        assertFalse(strength.isMobilityOrStretching)
    }

    @Test
    fun categoryFromTheApiWinsOverTheTypes() {
        assertEquals(
            WorkoutCategory.STRENGTH_CONDITIONING,
            workout(mobility, category = "StrengthConditioning").workoutCategory
        )
        assertEquals(WorkoutCategory.MOBILITY_FLEXIBILITY, workout(mobility).workoutCategory)
        assertEquals(WorkoutCategory.STRENGTH_CONDITIONING, workout(strength).workoutCategory)
    }

    @Test
    fun workoutSearchLooksInEveryTranslationNameDescriptionAndType() {
        val squat = workout(strength)

        assertTrue(squat.matches(""))
        assertTrue(squat.matches("   "))
        assertTrue(squat.matches("čučanj"))
        assertTrue(squat.matches("  SQUAT "))
        assertTrue(squat.matches("back straight"))
        assertTrue(squat.matches("snaga"))
        assertFalse(squat.matches("plank"))
    }

    // MARK: - Clients and profile

    @Test
    fun clientWithoutCreditsIsOutOfCredits() {
        assertTrue(Client(id = "c", credits = null).isOutOfCredits)
        assertTrue(Client(id = "c", credits = 0).isOutOfCredits)
        assertFalse(Client(id = "c", credits = 1).isOutOfCredits)
        assertEquals("Ana Primjer", Client(id = "c", firstName = "Ana", lastName = "Primjer").fullName)
    }

    @Test
    fun planIsReadFromTheApiValue() {
        assertEquals(ClientPlan.PRIVATE_COACHING, ClientPlan.from("PrivateCoaching"))
        assertEquals(ClientPlan.ONLINE_COACHING, ClientPlan.from("OnlineCoaching"))
        assertEquals(ClientPlan.MEMBERSHIP, ClientPlan.from("Membership"))
        assertNull(ClientPlan.from("privatecoaching"))
        assertNull(ClientPlan.from(null))
    }

    @Test
    fun onlyClientsAndCoachesHaveAPhoneInTheProfile() {
        fun profile(type: String?) = Profile(userId = "u", username = "demo", profileType = type)

        assertTrue(profile("Client").hasPhone)
        assertTrue(profile("Coach").hasPhone)
        assertFalse(profile("Administrator").hasPhone)
        assertTrue(profile("Administrator").hasPersonalData)
        assertFalse(profile(null).hasPersonalData)
    }

    // MARK: - Appointments

    private fun appointment(status: String, start: Instant) = Appointment(
        id = "appointment-1",
        startTime = start,
        endTime = start.plus(Duration.ofHours(1)),
        timeSlot = TimeSlot(id = "slot"),
        status = AppointmentStatus(id = status.lowercase(), name = status)
    )

    @Test
    fun approvedAppointmentIsActiveUntilItStartsThenCompleted() {
        val future = appointment(BusinessStatus.APPROVED, Instant.now().plus(Duration.ofDays(1)))
        val past = appointment(BusinessStatus.APPROVED, Instant.now().minus(Duration.ofDays(1)))
        val pending = appointment(BusinessStatus.PENDING, Instant.now().plus(Duration.ofDays(1)))

        assertTrue(future.isActive)
        assertFalse(future.isCompleted)
        assertFalse(past.isActive)
        assertTrue(past.isCompleted)
        assertFalse(pending.isActive)
        assertFalse(pending.isCompleted)
    }

    @Test
    fun requestedAppointmentInProgressIsShownAsApproved() {
        val created = Instant.parse("2026-11-01T10:00:00Z")
        val inProgress = MyAppointmentRequest(appointment("InProgress", created), created, created)
        val pending = MyAppointmentRequest(appointment(BusinessStatus.PENDING, created), created, created)

        val shown = SentAppointmentRequest.fromNewAppointment(inProgress)

        assertEquals("Approved", shown.status.name)
        assertEquals("appointment-1", shown.id)
        assertEquals(SentAppointmentRequest.NEW_APPOINTMENT_TYPE_NAME, shown.type.name)
        assertEquals(BusinessStatus.PENDING, SentAppointmentRequest.fromNewAppointment(pending).status.name)
    }

    // MARK: - Chat

    private val coach = ChatParticipant(id = "coach-1", userId = "AAAA-coach", fullName = "Trener Demo")
    private val client = ChatParticipant(id = "client-1", userId = "bbbb-client", fullName = "Klijent Demo")
    private val conversation = ChatConversation(id = "conv", coach = coach, client = client)

    @Test
    fun theOtherParticipantIsTheClientForTheCoachAndTheCoachForOthers() {
        assertEquals(client, conversation.otherParticipant("aaaa-COACH"))
        assertEquals(coach, conversation.otherParticipant("bbbb-client"))
        assertEquals(coach, conversation.otherParticipant(null))
    }

    @Test
    fun messageKindsAndEmptyText() {
        val at = Instant.parse("2026-11-01T10:00:00Z")
        fun message(type: String?, content: String?, attachment: ChatAttachment? = null) =
            ChatMessage(id = "m", conversationId = "conv", senderUserId = "u", content = content, createdAt = at, type = type, attachment = attachment)

        assertTrue(message("image", "", ChatAttachment(id = "a")).isImage)
        assertFalse(message("image", "", null).isImage)
        assertTrue(message("workout", null).isWorkout)
        assertNull(message("text", "").text)
        assertEquals("Bok", message("text", "Bok").text)
        assertTrue(ChatAttachment(id = "a", contentType = "image/gif").isGif)
        assertFalse(ChatAttachment(id = "a").isGif)
    }

    // MARK: - Body measurements

    @Test
    fun everyMeasurementWheelStartsInsideItsRange() {
        val keys = listOf("height", "weight", "shoulders", "chest", "upper_arm", "waist", "thigh", "calves", "glutes")
        for (key in keys) {
            val wheel = measurementWheel(key)
            assertTrue("$key starts at ${wheel.start}", wheel.start.toInt() in wheel.range)
        }
        assertEquals(0..300, measurementWheel("unknown").range)
    }
}
