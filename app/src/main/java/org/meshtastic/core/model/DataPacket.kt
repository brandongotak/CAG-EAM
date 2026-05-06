package org.meshtastic.core.model

import android.os.Parcel
import android.os.Parcelable

/**
 * Stub matching Meshtastic-Android DataPacket (org.meshtastic.core.model.DataPacket).
 * Field read/write order MUST exactly match Meshtastic's readFromParcel / writeToParcel.
 * Source: Meshtastic-Android core/model DataPacket.kt + ByteStringParceler.
 *
 * Used two ways:
 *  - CREATOR.createFromParcel  → deserialise incoming broadcast intents
 *  - writeToParcel             → serialise the packet for IBinder.transact() send call
 */
class DataPacket() : Parcelable {

    var to: String? = ID_BROADCAST
    var bytes: ByteArray? = null
    var dataType: Int = 0
    var from: String? = ID_LOCAL
    var time: Long = System.currentTimeMillis()
    var id: Int = 0
    var channel: Int = 0

    /** Text content — non-null only for TEXT_MESSAGE_APP packets */
    val text: String? get() = if (dataType == TYPE_TEXT_MESSAGE) bytes?.let { String(it) } else null

    constructor(
        to: String?,
        bytes: ByteArray?,
        dataType: Int,
        channel: Int = 0,
        from: String? = ID_LOCAL,
        id: Int = 0,
    ) : this() {
        this.to = to
        this.bytes = bytes
        this.dataType = dataType
        this.channel = channel
        this.from = from
        this.id = id
    }

    override fun describeContents() = 0

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(to)                       // to: String?
        parcel.writeByteArray(bytes)                 // bytes: ByteString? via ByteStringParceler = writeByteArray
        parcel.writeInt(dataType)                    // dataType: Int
        parcel.writeString(from)                     // from: String?
        parcel.writeLong(time)                       // time: Long
        parcel.writeInt(id)                          // id: Int
        parcel.writeInt(1); parcel.writeString("UNKNOWN")   // status: non-null flag + name string (readFromParcel format)
        parcel.writeInt(0)                           // hopLimit: Int
        parcel.writeInt(channel)                     // channel: Int
        parcel.writeInt(1)                           // wantAck: Boolean (true)
        parcel.writeInt(0)                           // hopStart: Int
        parcel.writeFloat(0f)                        // snr: Float
        parcel.writeInt(0)                           // rssi: Int
        parcel.writeInt(0)                           // replyId: Int? null flag
        parcel.writeInt(0)                           // relayNode: Int? null flag
        parcel.writeInt(0)                           // relays: Int
        parcel.writeInt(0)                           // viaMqtt: Boolean (false)
        parcel.writeInt(0)                           // emoji: Int
        parcel.writeByteArray(null)                  // sfppHash: ByteString? null via ByteStringParceler
        parcel.writeInt(0)                           // transportMechanism: Int
    }

    companion object {
        const val ID_BROADCAST = "^all"
        const val ID_LOCAL = "^local"
        const val TYPE_TEXT_MESSAGE = 1  // PortNum.TEXT_MESSAGE_APP

        @JvmField
        val CREATOR = object : Parcelable.Creator<DataPacket> {
            override fun createFromParcel(parcel: Parcel): DataPacket {
                val p = DataPacket()
                p.to       = parcel.readString()
                p.bytes    = parcel.createByteArray()       // ByteStringParceler = createByteArray
                p.dataType = parcel.readInt()
                p.from     = parcel.readString()
                p.time     = parcel.readLong()
                p.id       = parcel.readInt()
                // status: Int flag + name String (readFromParcel format)
                if (parcel.readInt() != 0) parcel.readString()
                parcel.readInt()                            // hopLimit
                p.channel  = parcel.readInt()
                parcel.readInt()                            // wantAck
                parcel.readInt()                            // hopStart
                parcel.readFloat()                          // snr
                parcel.readInt()                            // rssi
                if (parcel.readInt() != 0) parcel.readInt() // replyId: Int?
                if (parcel.readInt() != 0) parcel.readInt() // relayNode: Int?
                parcel.readInt()                            // relays
                parcel.readInt()                            // viaMqtt
                parcel.readInt()                            // emoji
                parcel.createByteArray()                    // sfppHash via ByteStringParceler
                parcel.readInt()                            // transportMechanism
                return p
            }
            override fun newArray(size: Int) = arrayOfNulls<DataPacket>(size)
        }
    }
}
