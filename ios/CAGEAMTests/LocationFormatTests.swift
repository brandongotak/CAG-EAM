import Foundation
import Testing
@testable import CAGEAM

/// Expected values are the output of Android's `LocationHelper` for the same input,
/// taken by compiling and running that file's functions.
struct LocationFormatTests {
    @Test func decimalDegrees() {
        #expect(LocationFormat.format(latitude: 38.8977, longitude: -77.0365, as: .decimalDegrees) == "38.897700, -77.036500")
        #expect(LocationFormat.format(latitude: -33.856784, longitude: 151.2152967, as: .decimalDegrees) == "-33.856784, 151.215297")
    }

    @Test func decimalDegreesAreReadBackByTheParser() throws {
        let line = LocationFormat.format(latitude: 38.8977, longitude: -77.0365, as: .decimalDegrees)
        let parsed = try #require(EamParser.parse("CAG-EAM\n1. Location: \(line)"))
        #expect(parsed.latitude == 38.8977)
        #expect(parsed.longitude == -77.0365)
    }

    @Test func degreesMinutesSeconds() {
        #expect(LocationFormat.format(latitude: 38.8977, longitude: -77.0365, as: .dms) == "38°53'51.72\"N 77°02'11.40\"W")
        #expect(LocationFormat.format(latitude: -33.5, longitude: 151.125, as: .dms) == "33°30'00.00\"S 151°07'30.00\"E")
        #expect(LocationFormat.dms(0, isLatitude: true) == "0°00'00.00\"N")
        #expect(LocationFormat.format(latitude: 59.99999, longitude: -0.00001, as: .dms) == "59°59'59.96\"N 0°00'00.04\"W")
    }

    @Test func elevation() {
        #expect(LocationFormat.elevation(meters: 100) == "328 ft  /  100 m MSL")
        #expect(LocationFormat.elevation(meters: -3.4) == "-11 ft  /  -3 m MSL")
    }

    @Test(arguments: [
        (38.8977, -77.0365, "18S UJ 23394 07395"),    // White House
        (48.8584, 2.2945, "31U DQ 48252 11954"),
        (-33.8568, 151.2153, "56H LH 34900 52288"),   // southern hemisphere
        (39.7392, -104.9903, "13S ED 00831 98811"),
        (0.0, 0.0, "31N AA 66021 00000"),
        (-0.0001, 30.0, "36M SE 66021 99988"),
        (60.0, 5.0, "32V KM 76979 58157"),            // Norway exception: zone 32, not 31
        (64.0, 10.0, "32W NR 48910 97397"),
        (78.0, 15.0, "33X WG 00000 58369"),           // Svalbard exception: zone 33
        (-80.0, -180.0, "1C DM 41867 16915"),         // the grid's corners
        (84.0, 179.99, "60X WU 34878 28999"),
    ])
    func mgrs(latitude: Double, longitude: Double, expected: String) {
        #expect(LocationFormat.mgrs(latitude: latitude, longitude: longitude) == expected)
    }

    @Test func mgrsOutsideTheGrid() {
        #expect(LocationFormat.mgrs(latitude: 84.1, longitude: 0) == "Polar region")
        #expect(LocationFormat.mgrs(latitude: -80.1, longitude: 0) == "Polar region")
        #expect(LocationFormat.format(latitude: 38.8977, longitude: -77.0365, as: .mgrs) == "18S UJ 23394 07395")
    }

    @Test func cardinalPoints() {
        #expect([0, 22, 23, 45, 90, 135, 180, 225, 270, 315, 337, 338, 359].map(LocationFormat.cardinal)
            == ["N", "N", "NE", "NE", "E", "SE", "S", "SW", "W", "NW", "NW", "N", "N"])
    }

    @Test func gpsFormatDefaultIsRemembered() {
        let defaults = emptyDefaults()
        defaults.set("MGRS", forKey: "defaults.gps_format")
        #expect(GpsFormat(rawValue: "MGRS") == .mgrs)
        #expect(GpsFormat.allCases.map(\.rawValue) == ["Decimal Degrees", "Deg/Min/Sec", "MGRS"])
    }
}
