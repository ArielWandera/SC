package com.sentecheck.v2

import com.sentecheck.v2.data.db.TransactionTypes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionTypesTest {

    @Test
    fun `IN and OUT have no overlap`() {
        val overlap = TransactionTypes.IN.intersect(TransactionTypes.OUT.toSet())
        assertTrue("Overlap found: $overlap", overlap.isEmpty())
    }

    @Test
    fun `SPENDING is a subset of OUT`() {
        assertTrue(TransactionTypes.OUT.containsAll(TransactionTypes.SPENDING))
    }

    @Test
    fun `BUNDLE is a subset of OUT`() {
        assertTrue(TransactionTypes.OUT.containsAll(TransactionTypes.BUNDLE))
    }

    @Test
    fun `COMBO_BUNDLE is in BUNDLE`() {
        assertTrue(TransactionTypes.BUNDLE.contains("COMBO_BUNDLE"))
    }

    @Test
    fun `COMBO_BUNDLE is in OUT`() {
        assertTrue(TransactionTypes.OUT.contains("COMBO_BUNDLE"))
    }

    @Test
    fun `all OUT types are in ALL_VALID`() {
        assertTrue(TransactionTypes.ALL_VALID.containsAll(TransactionTypes.OUT))
    }

    @Test
    fun `all IN types are in ALL_VALID`() {
        assertTrue(TransactionTypes.ALL_VALID.containsAll(TransactionTypes.IN))
    }

    @Test
    fun `no duplicate types within any list`() {
        fun List<String>.hasDuplicates() = size != toSet().size
        assertFalse(TransactionTypes.IN.hasDuplicates())
        assertFalse(TransactionTypes.OUT.hasDuplicates())
        assertFalse(TransactionTypes.BUNDLE.hasDuplicates())
        assertFalse(TransactionTypes.SPENDING.hasDuplicates())
    }
}
