package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxSection
import dev.ink.moxianji.designsystem.MoxSub
import kotlinx.coroutines.launch

/** MCP：填服务器地址就能接第三方工具（HTTP JSON-RPC，不做 OAuth）。 */
@Composable
fun McpScreen(store: McpStore, onBack: () -> Unit) {
    val version = store.version
    val servers = store.all()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var headers by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("MCP 服务器", "${servers.count { it.enabled }} 台启用", onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { MoxNotice("填 JSON-RPC 地址（多数是 https://host/mcp）。模型用 mcp_tools / mcp_call 调用；需要鉴权就在请求头里写 Authorization: Bearer …") }
            if (servers.isNotEmpty()) {
                item { MoxSection("已配置") }
                item {
                    MoxGroup {
                        servers.forEach { server ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable { store.toggle(server.name) }) {
                                    Text(server.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MoxInk)
                                    Text(server.url, fontSize = 11.sp, color = MoxSub, maxLines = 1)
                                }
                                MoxChip("测试") {
                                    notice = "正在连 ${server.name}…"
                                    scope.launch {
                                        notice = runCatching {
                                            val tools = dev.ink.moxianji.domain.tools.McpClient.listTools(server)
                                            "✓ ${server.name} 可用，${tools.size} 个工具：${tools.take(8).joinToString("、") { it.first }}"
                                        }.getOrElse { "✗ ${server.name}：${it.message?.take(120)}" }
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                MoxChip(if (server.enabled) "已启用" else "启用", selected = server.enabled) { store.toggle(server.name) }
                                Spacer(Modifier.width(6.dp))
                                MoxChip("删除") { store.remove(server.name) }
                            }
                        }
                    }
                }
            }
            notice?.let { item { MoxNotice(it) } }
            item { MoxSection("内置预设") }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoxChip("一键添加「小红书」MCP") {
                        store.upsert(BuiltinXhsServer)
                        notice = "已添加内置小红书 MCP（需要本机先跑起 xiaohongshu-mcp，默认 18060 端口）"
                    }
                    if (servers.any { it.name == "小红书" }) {
                        MoxChip("在线检查") {
                            notice = "地址：${servers.first { it.name == "小红书" }.url}（把它改成你实际运行的地址）"
                        }
                    }
                }
            }
            item { MoxSection("添加服务器") }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp)) {
                    MoxField("名称", name, { name = it }, placeholder = "例如 我的工具")
                    MoxField("地址", url, { url = it }, placeholder = "https://example.com/mcp")
                    MoxField("请求头（每行一个 Key: Value）", headers, { headers = it }, placeholder = "Authorization: Bearer xxx", multiline = true)
                    Spacer(Modifier.height(8.dp))
                    MoxPrimaryButton("保存") {
                        if (name.isBlank() || url.isBlank()) {
                            notice = "名称和地址都要填"
                        } else {
                            store.upsert(McpServer(name.trim(), url.trim(), headers))
                            notice = "已保存「${name.trim()}」"
                            name = ""; url = ""; headers = ""
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}
