import json
from collections.abc import Generator
from typing import Any

import requests

from dify_plugin import Tool
from dify_plugin.entities.tool import ToolInvokeMessage


class GenerateDocumentTool(Tool):
    def _invoke(self, tool_parameters: dict[str, Any]) -> Generator[ToolInvokeMessage]:
        base_url = self.runtime.credentials.get("base_url", "http://localhost:8080").rstrip("/")
        api_key = self.runtime.credentials.get("api_key", "")

        template_id = tool_parameters["template_id"]
        output_format = tool_parameters.get("output_format", "docx")
        data_json_str = tool_parameters["data_json"]

        try:
            data_json = json.loads(data_json_str)
        except json.JSONDecodeError as e:
            yield self.create_text_message(f"JSON 数据解析失败: {e}")
            return

        payload = {
            "templateId": template_id,
            "outputFormat": output_format,
            "dataJson": data_json,
            "async": False,
        }

        resp = requests.post(
            f"{base_url}/api/v1/generate",
            headers={
                "Content-Type": "application/json",
                "X-API-Key": api_key,
            },
            json=payload,
            timeout=60,
        )

        if resp.status_code != 200:
            error_body = resp.text
            yield self.create_text_message(
                f"文档生成失败 (HTTP {resp.status_code}): {error_body}"
            )
            return

        result = resp.json()
        data = result.get("data", {})

        download_url = data.get("downloadUrl", "")
        file_size = data.get("fileSize", 0)

        file_info = {
            "download_url": download_url,
            "file_size": file_size,
            "output_format": output_format,
            "template_id": template_id,
        }

        yield self.create_json_message(file_info)

        if download_url:
            file_name = f"generated.{output_format}"
            yield self.create_text_message(
                f"文档已生成！大小: {file_size} bytes, 下载链接: {download_url}"
            )
