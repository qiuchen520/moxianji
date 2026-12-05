package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.imePadding
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxHairline
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxSub

/** 一个内置的纯 HTML 小游戏（离线、单文件、不联网）。 */
private data class Game(val id: String, val name: String, val hint: String, val html: String)

private val GAMES: List<Game> = listOf(
    Game("g2048", "2048", "滑动合并，越合越大", Html2048),
    Game("snake", "贪吃蛇", "方向键或下面的按钮", HtmlSnake),
    Game("pairs", "记忆翻牌", "翻开两张一样的就消掉", HtmlPairs),
)

/**
 * 娱乐：内置 HTML5 小游戏，直接在应用内的 WebView 里跑。
 * 重要功能（聊天/酒馆/设置）继续用原生 Compose，只有这类轻娱乐走 HTML。
 */
@Composable
fun GamesScreen(onBack: () -> Unit) {
    var playing by remember { mutableStateOf<Game?>(null) }
    val game = playing
    if (game != null) {
        Box(Modifier.fillMaxSize().background(Color(0xFF16181C))) {
            HtmlViewer(game.html, Modifier.fillMaxSize())
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xCCFFFFFF))
                    .clickable { playing = null },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = "返回", tint = Color(0xFF16181C), modifier = Modifier.size(20.dp))
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color.White).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = "返回", tint = MoxInk, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("娱乐", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = MoxInk)
                Text("离线小游戏，不联网", fontSize = 12.sp, color = MoxSub)
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                MoxGroup {
                    GAMES.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().clickable { playing = item }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFE4EFFF)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    item.name.take(2),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF2F6BFF),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontSize = 15.sp, color = MoxInk)
                                Text(item.hint, fontSize = 12.sp, color = MoxSub)
                            }
                        }
                        if (item != GAMES.last()) {
                            Box(Modifier.fillMaxWidth().padding(start = 68.dp).height(1.dp).background(MoxHairline))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }.imePadding()
}

private const val HtmlHead = """<!doctype html><html lang="zh"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<style>
:root{color-scheme:dark}
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;
background:#111317;color:#e9edf2;font-family:system-ui,-apple-system,"Noto Sans SC",sans-serif;user-select:none}
h1{font-size:15px;font-weight:600;margin:0 0 10px;color:#8a9099;letter-spacing:.02em}
.tip{font-size:12px;color:#8a9099;margin-top:12px}
button{font:inherit;color:#e9edf2;background:#1b1f26;border:1px solid #2a303a;border-radius:14px;padding:10px 16px}
button:active{background:#242a33}
</style></head><body>"""

private const val Html2048 = HtmlHead + """
<h1>2048</h1>
<div id="score" style="font-size:13px;color:#8a9099;margin-bottom:8px">分数 0</div>
<div id="grid" style="display:grid;grid-template-columns:repeat(4,72px);gap:8px;background:#1b1f26;padding:8px;border-radius:20px"></div>
<div class="tip">滑动屏幕，或者点下面按钮</div>
<div style="display:flex;gap:8px;margin-top:10px">
<button onclick="move(0)">←</button><button onclick="move(1)">↑</button>
<button onclick="move(2)">→</button><button onclick="move(3)">↓</button>
</div>
<div style="margin-top:10px"><button onclick="restart()">重开</button></div>
<script>
var N=4,board,score;
function empty(){var a=[];for(var i=0;i<N*N;i++)if(!board[i])a.push(i);return a}
function add(){var e=empty();if(!e.length)return;var i=e[Math.floor(Math.random()*e.length)];board[i]=Math.random()<0.9?2:4}
function restart(){board=new Array(N*N);score=0;add();add();draw()}
function draw(){var g=document.getElementById('grid');g.innerHTML='';
for(var i=0;i<N*N;i++){var v=board[i]||0;var d=document.createElement('div');
d.style.cssText='width:72px;height:72px;border-radius:16px;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:'+(v>999?20:v>99?24:28)+'px;background:'+(v?'#2f6bff':'#232830')+';color:'+(v?'#fff':'transparent')+';opacity:'+(v?(Math.min(1,0.35+Math.log2(v)/12)):1);
d.textContent=v||'';g.appendChild(d)}
document.getElementById('score').textContent='分数 '+score}
function move(dir){var moved=false;var line=[];
for(var i=0;i<N;i++){var idx=[];
for(var j=0;j<N;j++){var r=dir==1||dir==3?(dir==1?j:N-1-j):i;var c=dir==1||dir==3?i:(dir==0?j:N-1-j);idx.push(r*N+c)}
var vals=idx.map(function(k){return board[k]||0}).filter(function(v){return v});
var out=[];for(var k=0;k<vals.length;k++){if(k+1<vals.length&&vals[k]===vals[k+1]){out.push(vals[k]*2);score+=vals[k]*2;k++}else out.push(vals[k])}
while(out.length<N)out.push(0);
for(var k=0;k<N;k++){if((board[idx[k]]||0)!==out[k])moved=true;board[idx[k]]=out[k]}}
if(moved){add();draw()}else draw()}
var sx=0,sy=0;
document.addEventListener('touchstart',function(e){sx=e.touches[0].clientX;sy=e.touches[0].clientY},{passive:true});
document.addEventListener('touchend',function(e){var dx=e.changedTouches[0].clientX-sx,dy=e.changedTouches[0].clientY-sy;
if(Math.abs(dx)<24&&Math.abs(dy)<24)return;
if(Math.abs(dx)>Math.abs(dy))move(dx>0?2:0);else move(dy>0?3:1)},{passive:true});
document.addEventListener('keydown',function(e){var m={ArrowLeft:0,ArrowUp:1,ArrowRight:2,ArrowDown:3}[e.key];if(m!==undefined){e.preventDefault();move(m)}});
restart();
</script></body></html>"""

private const val HtmlSnake = HtmlHead + """
<h1>贪吃蛇</h1>
<canvas id="c" width="320" height="320" style="background:#1b1f26;border-radius:20px;touch-action:none"></canvas>
<div class="tip">方向键、滑动屏幕，或点下面按钮</div>
<div style="display:flex;gap:8px;margin-top:10px">
<button onclick="setDir(0,-1)">↑</button><button onclick="setDir(-1,0)">←</button>
<button onclick="setDir(1,0)">→</button><button onclick="setDir(0,1)">↓</button>
</div>
<div style="margin-top:10px"><button onclick="restart()">重开</button></div>
<script>
var ctx=document.getElementById('c').getContext('2d'),G=16,S=20;
var snake,dir,food,timer,dead;
function restart(){snake=[{x:8,y:8}];dir={x:1,y:0};dead=false;place();clearInterval(timer);timer=setInterval(tick,140);draw()}
function place(){do{food={x:Math.floor(Math.random()*G),y:Math.floor(Math.random()*G)}}
while(snake.some(function(p){return p.x===food.x&&p.y===food.y}))}
function setDir(x,y){if(dead)return;if(x===-dir.x&&y===-dir.y)return;dir={x:x,y:y}}
function tick(){if(dead)return;var h={x:snake[0].x+dir.x,y:snake[0].y+dir.y};
if(h.x<0||h.y<0||h.x>=G||h.y>=G||snake.some(function(p){return p.x===h.x&&p.y===h.y})){dead=true;draw();return}
snake.unshift(h);if(h.x===food.x&&h.y===food.y)place();else snake.pop();draw()}
function draw(){ctx.fillStyle='#1b1f26';ctx.fillRect(0,0,320,320);
ctx.fillStyle='#2f6bff';snake.forEach(function(p,i){ctx.globalAlpha=i?0.75:1;ctx.fillRect(p.x*S+1,p.y*S+1,S-2,S-2)});
ctx.globalAlpha=1;ctx.fillStyle='#e0a24e';ctx.fillRect(food.x*S+4,food.y*S+4,S-8,S-8);
if(dead){ctx.fillStyle='rgba(17,19,23,.7)';ctx.fillRect(0,0,320,320);ctx.fillStyle='#e9edf2';ctx.font='16px system-ui';ctx.textAlign='center';ctx.fillText('撞到了，点重开',160,164)}}
var sx=0,sy=0;
document.addEventListener('touchstart',function(e){sx=e.touches[0].clientX;sy=e.touches[0].clientY},{passive:true});
document.addEventListener('touchend',function(e){var dx=e.changedTouches[0].clientX-sx,dy=e.changedTouches[0].clientY-sy;
if(Math.abs(dx)<20&&Math.abs(dy)<20)return;
if(Math.abs(dx)>Math.abs(dy))setDir(dx>0?1:-1,0);else setDir(0,dy>0?1:-1)},{passive:true});
document.addEventListener('keydown',function(e){var m={ArrowLeft:[-1,0],ArrowUp:[0,-1],ArrowRight:[1,0],ArrowDown:[0,1]}[e.key];
if(m){e.preventDefault();setDir(m[0],m[1])}});
restart();
</script></body></html>"""

private const val HtmlPairs = HtmlHead + """
<h1>记忆翻牌</h1>
<div id="board" style="display:grid;grid-template-columns:repeat(4,70px);gap:8px"></div>
<div class="tip" id="msg">翻开两张一样的就消掉</div>
<div style="margin-top:12px"><button onclick="restart()">重开</button></div>
<script>
var vals,revealed,first,lock,done;
function restart(){
vals=['A','B','C','D','A','B','C','D'].sort(function(){return Math.random()-0.5});
revealed=[];for(var i=0;i<8;i++)revealed.push(false);
first=null;lock=false;done=0;setMsg('翻开两张一样的就消掉');draw()}
function setMsg(t){document.getElementById('msg').textContent=t}
function draw(){var b=document.getElementById('board');b.innerHTML='';
for(var i=0;i<8;i++){(function(i){
var d=document.createElement('button');
d.style.cssText='width:70px;height:70px;border-radius:16px;font-size:24px;font-weight:700';
if(revealed[i]){d.textContent=vals[i];d.style.background='#2f6bff';d.style.color='#fff';d.style.border='1px solid #2f6bff'}
else{d.textContent='';d.style.background='#1b1f26';d.style.color='transparent';d.style.border='1px solid #2a303a'}
d.onclick=function(){flip(i)};b.appendChild(d)})(i)}}
function flip(i){
if(lock||revealed[i])return;
revealed[i]=true;
if(first===null){first=i;draw();return}
var a=first;first=null;
if(vals[a]===vals[i]){done++;draw();
if(done===4)setMsg('全消完，点重开再来一局');return}
lock=true;setMsg('不一样，翻回去');draw();
setTimeout(function(){revealed[a]=false;revealed[i]=false;lock=false;setMsg('再来');draw()},560)}
restart();
</script></body></html>"""
