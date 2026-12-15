package party.jml.partyboi.workqueue.admin

import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.html.*
import kotlinx.serialization.json.Json
import party.jml.partyboi.system.admin.renderJson
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.workqueue.Task
import party.jml.partyboi.workqueue.TaskRow
import party.jml.partyboi.workqueue.TaskState

/** The work queue: what the server did in the background, for finding out why something didn't happen. */
object AdminTasksPage {
    fun renderList(tasks: List<TaskRow>, tz: TimeZone) = DsPage("Tasks") {
        h1 { +"Tasks" }
        if (tasks.isEmpty()) {
            p { +"No tasks yet." }
            return@DsPage
        }
        div {
            attributes["role"] = "region"
            attributes["aria-label"] = "Tasks"
            attributes["tabindex"] = "0"
            table(classes = "lead") {
                thead {
                    tr {
                        th { scope = ThScope.col; +"Task" }
                        th { scope = ThScope.col; +"State" }
                        th { scope = ThScope.col; +"Created" }
                        th { scope = ThScope.col; +"Started" }
                        th { scope = ThScope.col; +"Finished" }
                    }
                }
                tbody {
                    tasks.forEach { task ->
                        tr {
                            th { scope = ThScope.row; a(href = "/admin/tasks/${task.id}") { +task.typeName } }
                            td { +task.state.word }
                            td { +task.createdAt.displayDateTime(tz) }
                            td { +time(task.startedAt, tz) }
                            td { +time(task.finishedAt, tz) }
                        }
                    }
                }
            }
        }
    }

    fun renderDetails(task: TaskRow, tz: TimeZone) = DsPage(task.typeName) {
        h1 { +task.typeName }
        dl {
            dt { +"State" }; dd { +task.state.word }
            dt { +"Created" }; dd { +task.createdAt.displayDateTime(tz) }
            task.startedAt?.let { dt { +"Started" }; dd { +it.displayDateTime(tz) } }
            task.finishedAt?.let { dt { +"Finished" }; dd { +it.displayDateTime(tz) } }
            dt { +"Id" }; dd { code { +task.id.toString() } }
        }
        section {
            attributes["aria-labelledby"] = "payload-title"
            h2 { id = "payload-title"; +"What it was given" }
            renderJson(Json.encodeToString(Task.serializer(), task.task), "payload-title")
        }
    }

    private val TaskRow.typeName get() = task::class.simpleName ?: "Unknown task"

    private val TaskState.word
        get() = when (this) {
            TaskState.Pending -> "Waiting"
            TaskState.Working -> "Running"
            TaskState.Success -> "Done"
            TaskState.Failed -> "Failed"
            TaskState.Discarded -> "Discarded"
        }

    private fun time(time: Instant?, tz: TimeZone): String = time?.displayDateTime(tz) ?: ""
}
