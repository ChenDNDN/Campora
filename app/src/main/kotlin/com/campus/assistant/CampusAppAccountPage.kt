package com.campus.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Independent app account; deliberately does not read or mutate school identity. */
@Composable internal fun CampusAppAccountPage(panel:Color,outline:Color,ink:Color,muted:Color) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(top=8.dp,bottom=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(82.dp).clip(CircleShape).background(panel),contentAlignment=Alignment.Center) {
                Icon(Icons.Default.Person,null,tint=ink,modifier=Modifier.size(46.dp))
            }
            Text("Campus Assistant",fontSize=26.sp,fontWeight=FontWeight.SemiBold,color=ink)
            Text("未登录",fontSize=15.sp,color=muted)
        }
        AccountCard(panel,outline) {
            listOf("QQ 登录","独立账户登录").forEachIndexed { i,label ->
                if(i>0) HorizontalDivider(Modifier.padding(horizontal=18.dp),color=outline)
                Row(Modifier.fillMaxWidth().settingsRowHeight().padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                    verticalAlignment=Alignment.CenterVertically) {
                    Text(label,Modifier.weight(1f),fontSize=16.sp,color=muted)
                    Text("暂未开放",fontSize=14.sp,color=muted)
                }
            }
        }
        Text("应用账户与学校统一身份认证相互独立。",fontSize=13.sp,color=muted)
    }
}
