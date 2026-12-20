import CoreLocation
import Observation

/// The phone's position and compass heading. Position runs while the Send tab is on
/// screen; the compass runs while its sheet is open. Counterpart of the GPS and compass
/// parts of Android's `AppViewModel`.
@MainActor
@Observable
final class LocationProvider: NSObject, CLLocationManagerDelegate {
    /// A position fix, cut down to what the app shows.
    struct Fix: Equatable, Sendable {
        var latitude: Double
        var longitude: Double
        /// Metres above mean sea level, or nil when the fix has no usable altitude.
        var altitude: Double?
    }

    private(set) var fix: Fix?
    /// True once the user has refused location access, or it is restricted on this phone.
    private(set) var denied = false
    /// Degrees from magnetic north, 0 up to 360. Nil until the sensor reports.
    private(set) var bearing: Double?

    @ObservationIgnored private let manager = CLLocationManager()
    @ObservationIgnored private var wantsLocation = false

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.headingFilter = 1
    }

    // MARK: - Position

    func startLocation() {
        wantsLocation = true
        apply(manager.authorizationStatus)
    }

    func stopLocation() {
        wantsLocation = false
        manager.stopUpdatingLocation()
    }

    private func apply(_ status: CLAuthorizationStatus) {
        denied = status == .denied || status == .restricted
        guard wantsLocation else { return }
        switch status {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse, .authorizedAlways: manager.startUpdatingLocation()
        default: fix = nil
        }
    }

    // MARK: - Compass

    static var compassAvailable: Bool { CLLocationManager.headingAvailable() }

    func startCompass() {
        bearing = nil
        manager.startUpdatingHeading()
    }

    func stopCompass() {
        manager.stopUpdatingHeading()
        bearing = nil
    }

    // MARK: - CLLocationManagerDelegate
    // Core Location calls these on the thread the manager was made on, which is the main one.

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        MainActor.assumeIsolated { apply(status) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let last = locations.last, last.horizontalAccuracy >= 0 else { return }
        let fix = Fix(
            latitude: last.coordinate.latitude,
            longitude: last.coordinate.longitude,
            altitude: last.verticalAccuracy > 0 ? last.altitude : nil
        )
        MainActor.assumeIsolated { self.fix = fix }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        // A fix that cannot be had yet is retried by Core Location; nothing to do.
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateHeading newHeading: CLHeading) {
        guard newHeading.headingAccuracy >= 0 else { return }
        let degrees = newHeading.magneticHeading
        MainActor.assumeIsolated { bearing = degrees }
    }

    nonisolated func locationManagerShouldDisplayHeadingCalibration(_ manager: CLLocationManager) -> Bool {
        true
    }
}
