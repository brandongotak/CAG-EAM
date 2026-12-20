import CoreLocation
import MapKit
import SwiftData
import SwiftUI

/// Chooses how the current position is written into line 1.
struct FillLocationSheet: View {
    let onFill: (String) -> Void
    @Environment(LocationProvider.self) private var location
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                if let fix = location.fix {
                    ForEach(GpsFormat.allCases) { format in
                        let value = LocationFormat.format(latitude: fix.latitude, longitude: fix.longitude, as: format)
                        Button {
                            onFill(value)
                            dismiss()
                        } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(format.rawValue).font(.subheadline.weight(.medium)).foregroundStyle(.primary)
                                Text(value).font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                        .accessibilityIdentifier("fill \(format.rawValue)")
                    }
                } else {
                    Text("GPS: waiting for signal...")
                }
            }
            .navigationTitle("Fill Line 1 As")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium])
    }
}

/// The phone's magnetic bearing in whole degrees, with its compass point.
struct CompassSheet: View {
    @Environment(LocationProvider.self) private var location
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            VStack(spacing: 8) {
                if let bearing = location.bearing {
                    let degrees = Int(bearing)
                    Text("\(degrees)°")
                        .font(.system(size: 72, weight: .semibold))
                        .monospacedDigit()
                    Text(LocationFormat.cardinal(degrees)).font(.largeTitle)
                    Text("Magnetic").font(.footnote).foregroundStyle(.secondary)
                } else {
                    ProgressView()
                    Text("Waiting for sensor...")
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .navigationTitle("Compass")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Close") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium])
        .onAppear { location.startCompass() }
        .onDisappear { location.stopCompass() }
    }
}

/// Every received EAM whose line 1 begins with decimal coordinates, as map markers.
struct EamMapView: View {
    @Query(sort: [SortDescriptor(\ReceivedMessage.timestamp, order: .reverse)])
    private var messages: [ReceivedMessage]
    @Environment(\.dismiss) private var dismiss

    private struct Pin: Identifiable {
        let id: PersistentIdentifier
        let title: String
        let coordinate: CLLocationCoordinate2D
    }

    private var pins: [Pin] {
        messages.compactMap { message in
            guard let latitude = message.latitude, let longitude = message.longitude else { return nil }
            let coordinate = CLLocationCoordinate2D(latitude: latitude, longitude: longitude)
            // Line 1 is free text, so the numbers may not be a place on Earth.
            guard CLLocationCoordinate2DIsValid(coordinate) else { return nil }
            return Pin(id: message.persistentModelID,
                       title: "\(message.displaySender) — \(message.numberText)",
                       coordinate: coordinate)
        }
    }

    var body: some View {
        let pins = pins
        // Opens on the newest located EAM, or on the middle of the United States.
        let start = pins.first.map {
            MKCoordinateRegion(center: $0.coordinate, span: MKCoordinateSpan(latitudeDelta: 0.5, longitudeDelta: 0.5))
        } ?? MKCoordinateRegion(center: CLLocationCoordinate2D(latitude: 39.5, longitude: -98.35),
                                span: MKCoordinateSpan(latitudeDelta: 35, longitudeDelta: 35))
        Map(initialPosition: .region(start)) {
            ForEach(pins) { pin in
                Marker(pin.title, coordinate: pin.coordinate)
            }
        }
        .safeAreaInset(edge: .top, alignment: .leading) {
            Button("Close Map", systemImage: "xmark") { dismiss() }
                .buttonStyle(.borderedProminent)
                .padding(.horizontal)
                .padding(.top, 4)
        }
        .safeAreaInset(edge: .bottom) {
            if pins.isEmpty {
                Text("No EAM locations yet.\nMarkers appear when received EAMs contain decimal GPS in Line 1.")
                    .font(.footnote)
                    .multilineTextAlignment(.center)
                    .padding(12)
                    .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 12))
                    .padding()
                    .accessibilityIdentifier("mapEmpty")
            }
        }
    }
}
