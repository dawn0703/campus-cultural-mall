# 外部模型生成记录

日期：2026-11-21。框架按三个成员模块调用外部模型生成，再经人工检查、修改与构建。

免费API优先策略：检查到OpenRouter、Groq、ModelScope、SiliconFlow、Gemini等免费服务的项目密钥未配置，因此未发起这些平台的调用；这不是额度耗尽，也没有绕过平台认证。按用户已授权的回退方案使用已配置的DeepSeek官方API。未调用Qwen。

| 模块 | 模型 | 输入tokens | 输出tokens | 生成文件 | 结束状态 |
| --- | --- | --- | --- | --- | --- |
| mzc | deepseek-flash | 1635 | 4679 | 9 | stop |
| wrh | deepseek-flash | 1678 | 5773 | 13 | stop |
| zhang | deepseek-flash | 1801 | 8682 | 26 | stop |

共3次生成请求、24248 tokens，生成48个文件；后续增加边界验证测试和交接文档。生成前后API账户余额差约0.08元，作为消耗参考，实际计费以平台用量账单为准。没有保存或发布账户余额明细。

检查与修订包括：公共返回和错误码、按HTTP方法限定公开接口、后台商品页面的ADMIN权限、SKU元数据不接受库存覆盖、首SKU建商品契约、线下收款确认、提货码长度、统一MZC接口返回包装、中文编码、CSRF真实令牌往返测试。

生成结果不是完整业务实现：Service目前为接口，Controller待实现部分返回501；未声称验证了下单或核销事务。原始模型响应、调用工具和API密钥均不随Git仓库发布。

## Zhang个人任务实现（2026-11-21）

再次检查免费平台密钥，OpenRouter/Groq/ModelScope/SiliconFlow/Gemini等仍未配置，因此未发起免费调用，未声称额度耗尽。按用户已授权回退使用DeepSeek官方deepseek-flash，未调用Qwen。

| 任务 | 输入tokens | 输出tokens | 结束状态 |
| --- | --- | --- | --- |
| auth | 3787 | 9737 | stop |
| orders | 6255 | 10161 | stop |
| commands | 11676 | 16384 | length |
| pages | 3495 | 13521 | stop |
| verification | 18785 | 13913 | stop |

共5次请求、107714 tokens。commands响应在测试文件处达到输出长度限制：只恢复了前面7个完整JSON文件对象，未应用不完整测试；测试通过独立verification任务生成，没有重复生成整套业务代码。所有生成代码经本地检查、修订与测试后提交。

生成范围：认证/安全、订单查询、事务协调、页面、测试及权限演示。原始响应和调用脚本仍排除在Git之外；没有向模型发送API密钥、数据库密码或本机凭据。余额接口未提供本轮可确认的扣款差额，不据此认定免费，费用以官方账单为准。

## Zhang集成收尾（2026-11-25）

免费平台OpenRouter/Groq/ModelScope/SiliconFlow/Gemini/Google/NVIDIA仍未配置密钥，因此未调用，不等于额度耗尽。按已有授权调用DeepSeek官方deepseek-flash共2次：集成代码26344 tokens（输入13053，输出13291），真实MySQL契约测试30684 tokens（输入21376，输出9308），合计57028 tokens。均正常结束，无自动重试；费用以官方账单为准。

审查后修正了生成结果的收藏API路径、Bean属性读取、Mapper Java/XML方法不一致、逐主键锁序、核销测试时钟、数据库当前读、库存与容量独立争抢场景。补充实际服务页面/权限检查和全写入后故障回滚检查。原始响应及本机脚本不发布，未发送私人配置或密钥。
