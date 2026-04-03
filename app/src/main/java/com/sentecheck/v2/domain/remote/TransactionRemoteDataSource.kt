package com.sentecheck.v2.domain.remote

// Stub data transfer object — unused in v1, populated in v2 when sync is added
data class TransactionDto(val id: Long, val amount: Long, val type: String)

// Contract for future v2 cloud sync — no network calls in v1
interface TransactionRemoteDataSource {
    suspend fun syncTransactions(since: Long): List<TransactionDto>
    suspend fun pushTransaction(transaction: TransactionDto): Boolean
}

// v1 no-op — returns empty results, never opens a socket
class NoOpTransactionRemoteDataSource : TransactionRemoteDataSource {
    override suspend fun syncTransactions(since: Long) = emptyList<TransactionDto>()
    override suspend fun pushTransaction(transaction: TransactionDto) = true
}
