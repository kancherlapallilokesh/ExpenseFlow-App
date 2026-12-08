package com.ai.expenseflow.utils

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.content.FileProvider
import com.ai.expenseflow.data.model.Expense
import java.io.File
import java.io.FileWriter

object CSVExporter {

    fun exportToCSV(context: Context, expenses: List<Expense>): Boolean {
        return try {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                ?: context.filesDir
            val file = File(dir, "ExpenseFlow_Export_${System.currentTimeMillis()}.csv")
            FileWriter(file).use { writer ->
                writer.append("ID,Title,Amount,Category,Date,Notes\n")
                expenses.forEach { e ->
                    writer.append("${e.id},${csv(e.title)},${e.amount},${csv(e.category)},${csv(DateUtils.format(e.date))},${csv(e.notes)}\n")
                }
            }
            shareCSV(context, file)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** RFC 4180 escaping: quotes doubled, field quoted; also neutralises spreadsheet formula injection. */
    private fun csv(value: String): String {
        val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    private fun shareCSV(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Expenses"))
    }
}
