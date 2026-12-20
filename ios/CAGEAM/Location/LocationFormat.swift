import Foundation

/// How a GPS fix is written into line 1. The names are the ones Android stores and shows.
enum GpsFormat: String, CaseIterable, Identifiable, Sendable {
    case decimalDegrees = "Decimal Degrees"
    case dms = "Deg/Min/Sec"
    case mgrs = "MGRS"

    var id: String { rawValue }
}

/// Coordinate text. A port of Android's `util/LocationHelper.kt`; the two apps must
/// write the same position the same way.
enum LocationFormat {
    // Numbers are always written with a full stop, whatever the phone's region, because
    // the receiving side only reads decimal coordinates in that form.
    private static let posix = Locale(identifier: "en_US_POSIX")

    static func format(latitude: Double, longitude: Double, as format: GpsFormat) -> String {
        switch format {
        case .decimalDegrees:
            String(format: "%.6f, %.6f", locale: posix, latitude, longitude)
        case .dms:
            "\(dms(latitude, isLatitude: true)) \(dms(longitude, isLatitude: false))"
        case .mgrs:
            mgrs(latitude: latitude, longitude: longitude)
        }
    }

    static func elevation(meters: Double) -> String {
        String(format: "%.0f ft  /  %.0f m MSL", locale: posix, meters * 3.28084, meters)
    }

    static func dms(_ degrees: Double, isLatitude: Bool) -> String {
        let a = abs(degrees)
        let d = Int(a)
        let minutesFull = (a - Double(d)) * 60
        let m = Int(minutesFull)
        let s = (minutesFull - Double(m)) * 60
        let direction = isLatitude ? (degrees >= 0 ? "N" : "S") : (degrees >= 0 ? "E" : "W")
        // Seconds are padded to two digits before the point: 07.50, not 7.50.
        var seconds = String(format: "%.2f", locale: posix, s)
        if seconds.count < 5 { seconds = String(repeating: "0", count: 5 - seconds.count) + seconds }
        let minutes = m < 10 ? "0\(m)" : "\(m)"
        return "\(d)°\(minutes)'\(seconds)\"\(direction)"
    }

    // MARK: - MGRS (WGS84, standard zones, non-polar)

    private static let a = 6378137.0          // WGS84 semi-major axis
    private static let e2 = 0.00669437999014  // first eccentricity squared
    private static let k0 = 0.9996            // UTM scale factor

    private static let latBands = Array("CDEFGHJKLMNPQRSTUVWX")
    private static let colLetters = ["ABCDEFGH", "JKLMNPQR", "STUVWXYZ"].map(Array.init)
    private static let rowLetters = ["ABCDEFGHJKLMNPQRSTUV", "FGHJKLMNPQRSTUVABCDE"].map(Array.init)

    /// A 1-metre MGRS reference such as `18S UJ 23394 07395`. Digits are cut, not rounded.
    static func mgrs(latitude lat: Double, longitude lon: Double) -> String {
        if lat > 84.0 || lat < -80.0 { return "Polar region" }

        // UTM zone number, with the Norway and Svalbard exceptions.
        var zone = Int((lon + 180.0) / 6.0) + 1
        if (56.0...63.9).contains(lat) && (3.0...11.9).contains(lon) { zone = 32 }
        if lat >= 72.0 {
            switch lon {
            case 0.0...8.9: zone = 31
            case 9.0...20.9: zone = 33
            case 21.0...32.9: zone = 35
            case 33.0...41.9: zone = 37
            default: break
            }
        }

        let latR = lat * .pi / 180
        let lonR = lon * .pi / 180
        let lon0R = Double((zone - 1) * 6 - 180 + 3) * .pi / 180

        let sinLat = sin(latR), cosLat = cos(latR), tanLat = tan(latR)
        let n = a / sqrt(1 - e2 * sinLat * sinLat)
        let t = tanLat * tanLat
        let c = (e2 / (1 - e2)) * cosLat * cosLat
        let av = cosLat * (lonR - lon0R)
        let ep2 = e2 / (1 - e2)

        let e4 = e2 * e2, e6 = e4 * e2
        let m1 = (1 - e2 / 4 - 3 * e4 / 64 - 5 * e6 / 256) * latR
        let m2 = (3 * e2 / 8 + 3 * e4 / 32 + 45 * e6 / 1024) * sin(2 * latR)
        let m3 = (15 * e4 / 256 + 45 * e6 / 1024) * sin(4 * latR)
        let m4 = (35 * e6 / 3072) * sin(6 * latR)
        let m = a * (m1 - m2 + m3 - m4)

        let av2 = av * av, av3 = av2 * av, av4 = av3 * av, av5 = av4 * av, av6 = av5 * av
        let eastTerm3 = (1 - t + c) * av3 / 6
        let eastTerm5 = (5 - 18 * t + t * t + 72 * c - 58 * ep2) * av5 / 120
        let easting = k0 * n * (av + eastTerm3 + eastTerm5) + 500000.0

        let northTerm4 = (5 - t + 9 * c + 4 * c * c) * av4 / 24
        let northTerm6 = (61 - 58 * t + t * t + 600 * c - 330 * ep2) * av6 / 720
        var northing = k0 * (m + n * tanLat * (av2 / 2 + northTerm4 + northTerm6))
        if lat < 0 { northing += 10_000_000.0 }

        let band = latBands[min(max(Int((lat + 80.0) / 8.0), 0), 19)]
        let cols = colLetters[(zone - 1) % 3]
        let rows = rowLetters[(zone - 1) % 2]
        let col = cols[min(max(Int(easting / 100_000) - 1, 0), cols.count - 1)]
        let row = rows[min(max(Int(northing / 100_000) % 20, 0), rows.count - 1)]
        let eastingInSquare = Int(easting.truncatingRemainder(dividingBy: 100_000))
        let northingInSquare = Int(northing.truncatingRemainder(dividingBy: 100_000))

        return "\(zone)\(band) \(col)\(row) "
            + String(format: "%05d %05d", locale: posix, eastingInSquare, northingInSquare)
    }

    // MARK: - Compass

    /// The eight-point compass name for a bearing in whole degrees.
    static func cardinal(_ degrees: Int) -> String {
        ["N", "NE", "E", "SE", "S", "SW", "W", "NW"][(degrees + 22) / 45 % 8]
    }
}
