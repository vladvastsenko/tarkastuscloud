package fi.vladi.tarkastuspoytakirja.model

/** Report fields are snapshots: catalog edits must never overwrite saved text or values. */
object SiteFieldSnapshots {
    fun independentFields(fields: List<CustomReportField>): List<CustomReportField> =
        fields.filter { it.sourceDefinitionId.isBlank() }

    fun hasFilledSiteFields(fields: List<CustomReportField>): Boolean =
        fields.any { it.sourceDefinitionId.isNotBlank() && it.value.isNotBlank() }

    fun hasMissing(fields: List<CustomReportField>, definitions: List<SiteFieldDefinition>): Boolean {
        val known = fields.mapTo(hashSetOf()) { it.sourceDefinitionId }
        return definitions.any { it.id.isNotBlank() && it.label.isNotBlank() && it.id !in known }
    }

    fun addMissing(fields: List<CustomReportField>, definitions: List<SiteFieldDefinition>): List<CustomReportField> {
        val known = fields.mapTo(hashSetOf()) { it.sourceDefinitionId }
        val added = definitions.mapNotNull { definition ->
            if (definition.id.isNotBlank() && definition.label.isNotBlank() && known.add(definition.id)) {
                CustomReportField(label = definition.label, sourceDefinitionId = definition.id)
            } else null
        }
        return if (added.isEmpty()) fields else fields + added
    }
}
