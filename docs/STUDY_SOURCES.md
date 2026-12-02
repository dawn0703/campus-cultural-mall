# 学习资料来源核查

核查日期为 2026-12-02。通过官方页面、公开索引和附件响应核对来源与年份。目录年份表示有条目，附件响应抽查单列记录。本文只保留来源链接与页码。转载和再利用许可尚未核实。

## 本机交付文件的接入

- 从 `D:\文件\ASC` 原样复制 2024 决赛任务说明（7 页）、2025 决赛通知（10 页）、2026 决赛小组任务说明（4 页）到预览副本 `runtime/study-materials/asc-{年份}.pdf`。原件未修改；该目录不入 Git。另一个部署环境需要单独复制资料，可用 `STUDY_MATERIAL_ROOT` 指定目录。
- 算法三份 PDF 只有同一个第三方 ZIP 下载入口，未作为题册上传。站内用上文已核实的 2024、2025 官方赛题入口替代。
- 四级、六级各三份 PDF 每份都是一页网盘入口，同一科目的三份使用相同地址，并无试题内容。站内用官方大纲和样卷入口替代。网盘和第三方 ZIP 未下载或执行。
- 当前为本机预览；对外分发 PDF 前仍需核对相关转载许可。

## ASC 世界大学生超级计算机竞赛

组委会站点为 `www.asc-events.net`。官网历史菜单列出 2012–2019、2020–2021、2022–2023 和 2024–2026，两个跨年区间各是一个届次入口。2027 届另有入口。这些是届次导航的覆盖范围。[ASC 官方历史入口](https://www.asc-events.net/StudentChallenge/)

| 届次 | 已核实的资料类型 | 依据 |
| --- | --- | --- |
| 2027 | 报名与日程公告。初赛列为 2027 年 1 月 11 日至 2 月 28 日，本次未找到公开初赛赛题。 | [ASC27 官方报名公告](https://www.asc-events.net/StudentChallenge/ASC27/Register.php) |
| 2026 | 初赛、决赛赛题公告。初赛页可查任务要求、答疑与通知附件链接。初赛附件有公开索引，本机直连抽查超时。决赛页可查任务说明和通知附件入口。 | [初赛](https://www.asc-events.net/StudentChallenge/ASC26/preliminary.php) · [决赛](https://www.asc-events.net/StudentChallenge/ASC26/final-competition.php) |
| 2025 | 初赛、决赛赛题公告。两页均列出通知附件入口，初赛附件的 HEAD 请求返回 `200 application/pdf`。 | [初赛](https://www.asc-events.net/StudentChallenge/ASC25/preliminary.php) · [决赛](https://www.asc-events.net/StudentChallenge/ASC25/preliminary-result.php) |
| 2024 | 官方决赛页公开任务说明与答疑，部分工作负载安排在决赛现场发布。初赛旧入口本机访问超时，未核实官方初赛通知。 | [ASC24 决赛页](https://www.asc-events.net/StudentChallenge/History/2024/index.html) |
| 2022–2023 | 历史回顾列出比赛应用与获奖信息，未从该页核实成套赛题。 | [ASC22–23 回顾](https://www.asc-events.net/StudentChallenge/History/2022-2023/index.html) |

**缺口**　2012–2019 和 2020–2021 仅核对了官网历史菜单。尚未核实 ASC 的逐届完整赛题包或独立官方样题集，也未逐项验证公告所提及的数据、代码和参赛附件。[ASC 官方历史入口](https://www.asc-events.net/StudentChallenge/)

## ICPC／ACM-ICPC

- **世界总决赛完整真题**　2025 巴库站官方题页列出 12 道正赛题及整套入口。2025 和 2024 两个官方题册直链的 HEAD 请求均返回 `200 application/pdf`。[2025 正赛题页](https://worldfinals.icpc.global/problems/2025/finals/index.html) · [2024 正赛题册](https://icpc.global/worldfinals/problems/2024-ICPC-World-Finals/icpc2024.pdf)
- **世界总决赛年份覆盖**　ICPC U 指向 `icpc.global` 的官方世界总决赛题库，该入口的静态响应要求 JavaScript。另可核对 GitHub Pages 索引，其目录按届标年，连续列出 1991–2025 共 35 届。该范围仅为索引覆盖，未逐届验证附件。1978 有早于该索引范围的官方题目文件索引，本机直连抽查超时，未核实该届完整性。标为 2026 的迪拜世决官网显示举办日期为 2027 年 4 月 4–9 日，本次未核实该届正赛题册。[ICPC U 入口](https://u.icpc.global/problems/) · [官方总决赛题库入口](https://icpc.global/worldfinals/problems) · [1991–2025 年度索引](https://icpcarchive.github.io/ICPC-World-Finals/) · [1978 官方题目文件索引](https://icpc.global/worldfinals/problems/1978-ICPC-World-Finals/1978.pdf#page=1) · [迪拜世决官网](https://wf.icpc.global/2026/)
- **区域赛正式赛题**　ICPC Foundation 说明其维护世界总决赛和区域赛题目档案。北欧亚赛区官方档案列出 1996–2026 年度条目，已核对 2024、2025 年赛页的正赛题册 PDF 入口。2026 年及其余年度附件未逐项确认。各地区覆盖仍需按赛站和届次核对。[ICPC Foundation 档案说明](https://foundation.icpc.global/archive/) · [北欧亚赛区年度档案](https://nerc.icpc.global/archive/) · [2024 赛页](https://nerc.icpc.global/regional/nef-2024.html) · [2025 赛页](https://nerc.icpc.global/regional/nef-2025.html)

**缺口**　未核实全部赛区、早期世决各届的完整题册，也未核实独立官方样题的跨届覆盖。此处的正赛题册与题目索引均按实际竞赛届次记录。

## CET-4 与 CET-6

官方来源为教育部教育考试院的中国教育考试网 `cet.neea.edu.cn`。考试大纲栏目链接到《全国大学英语四、六级考试大纲（2016 年修订版）》。下表页码为大纲印刷页码，PDF 目录在文件第 5 页。[官方考试大纲栏目](https://cet.neea.edu.cn/xhtml1/folder/16113/1588-1.htm) · [大纲目录索引](https://cet.neea.edu.cn/res/Home/1704/55b02330ac17274664f06d9d3db8249d.pdf#page=5)

| 考试 | 已核实的官方样卷 | 年份覆盖 | 依据 |
| --- | --- | --- | --- |
| CET-4 | 笔试样卷始于第 145 页，口试样卷始于第 164 页。 | 2016 年修订版样卷。 | [大纲目录索引](https://cet.neea.edu.cn/res/Home/1704/55b02330ac17274664f06d9d3db8249d.pdf#page=5) · [四级笔试结构](https://cet.neea.edu.cn/xhtml1/report/16123/196-1.htm) |
| CET-6 | 笔试样卷始于第 167 页，口试样卷始于第 187 页。 | 2016 年修订版样卷。 | [大纲目录索引](https://cet.neea.edu.cn/res/Home/1704/55b02330ac17274664f06d9d3db8249d.pdf#page=5) · [六级笔试结构](https://cet.neea.edu.cn/html1/report/16123/201-1.htm) |

**访问与覆盖缺口**　大纲栏目可访问，公开网页索引可核对 PDF 目录。本机对 PDF 直链的 HEAD 请求返回 403，网页工具直取正文也触及大小限制。2016 是大纲修订年份，本次未在官网核实 CET-4 或 CET-6 按年和 6 月／12 月考次公开的完整真题库，亦未核实英语样卷配套音视频的有效直链。[官方考试大纲栏目](https://cet.neea.edu.cn/xhtml1/folder/16113/1588-1.htm) · [官方笔试说明](https://cet.neea.edu.cn/html1/folder/16113/1586-1.htm)
