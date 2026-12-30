# 安全说明 / Security Policy

如你发现 `openGym-Watch6` 存在安全漏洞、隐私泄露风险或协议异常，请勿直接发布包含敏感细节的公开 Issue。

请通过邮箱私下联系作者 **SLZ**：[`3179382863@qq.com`](mailto:3179382863@qq.com)

建议邮件包含：
- 受影响的组件（手表端 `.rpk` / 手机桥 `.apk` / 接口协议）与版本号；
- 复现步骤或最小示例（**请勿附带真实 Watch Token、私钥或个人健康库数据**）。

## 开源合规说明
- 签名私钥（`signing/`、`wearable/sign/`）、闭源 SDK 二进制（`android/app/libs/*.aar`）、本地构建产物（`dist/`、`outputs/`）均被 `.gitignore` 严格排除，并由 `npm run check:public` 在每次提交与 CI 中自动扫描阻断。
