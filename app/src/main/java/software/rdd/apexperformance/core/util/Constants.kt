package software.rdd.apexperformance.core.util

object Permissions {
    const val CAN_GET_CLIENTS = "CanGetClients"
    const val CAN_GET_APPOINTMENTS = "CanGetAppointments"
    const val CAN_CREATE_APPOINTMENT = "CanCreateAppointment"
    const val CAN_GET_APPOINTMENT_REQUESTS = "CanGetAppointmentRequests"
}

// Roles from the token (ApplicationRoles on the API). The API checks every
// request itself; these only decide what the app shows.
object Roles {
    const val CLIENT = "Client"
    const val COACH = "Coach"
    const val ADMINISTRATOR = "Administrator"
    const val SUPER_ADMIN = "SuperAdmin"

    // Coaches and administrators. Only the known staff roles: a new role
    // (e.g. read-only) doesn't get the staff screens until it's added here.
    fun isStaff(role: String): Boolean = role == COACH || isAdministrator(role)

    // The API's SuperAdmin has every administrator permission and more.
    fun isAdministrator(role: String): Boolean = role == ADMINISTRATOR || role == SUPER_ADMIN

    // Approving or rejecting appointments and requests is for staff only; a
    // client sees their own bookings waiting for the coach, without the buttons.
    fun canApproveAppointments(role: String): Boolean = isStaff(role)

    // A coach's new client always gets that coach (the API adds them), so only
    // an administrator picks the coaches of a new client.
    fun canSelectCoachesOfNewClient(role: String): Boolean = isAdministrator(role)
}
