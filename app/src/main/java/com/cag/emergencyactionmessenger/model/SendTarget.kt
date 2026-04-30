package com.cag.emergencyactionmessenger.model

import com.cag.emergencyactionmessenger.data.ContactEntity
import com.cag.emergencyactionmessenger.data.ContactGroupEntity

sealed class SendTarget {
    data class Group(val group: ContactGroupEntity) : SendTarget()
    data class Individual(val contact: ContactEntity) : SendTarget()
    data class ManualNumber(val phoneNumber: String) : SendTarget()
    object None : SendTarget()
}
