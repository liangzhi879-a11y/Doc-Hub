import json
from collections.abc import Generator
from typing import Any

import requests

from dify_plugin import Tool
from dify_plugin.entities.tool import ToolInvokeMessage


class GenerateReportTool(Tool):
    def _invoke(self, tool_parameters: dict[str, Any]) -> Generator[ToolInvokeMessage]:
        base_url = self.runtime.credentials.get("base_url", "http://localhost:8080").rstrip("/")
        api_key = self.runtime.credentials.get("api_key", "")

        payload = {
            "report_title": tool_parameters.get("report_title", ""),
        }

        if "report_type" in tool_parameters and tool_parameters["report_type"]:
            payload["report_type"] = tool_parameters["report_type"]
        if "output_format" in tool_parameters:
            payload["output_format"] = tool_parameters["output_format"]

        data_items_str = tool_parameters.get("data_items", "[]")
        try:
            data_items = json.loads(data_items_str)
            payload["data_items"] = data_items
        except json.JSONDecodeError as e:
            yield self.create_text_message(f"数据项 JSON 解析失败: {e}")
            return

        resp = requests.post(
            f"{base_url}/api/v1/scenarios/report",
            headers={
                "Content-Type": "application/json",
                "X-API-Key": api_key,
            },
            json=payload,
            timeout=60,
        )

        if resp.status_code != 200:
            yield self.create_text_message(
                f"报表生成失败 (HTTP {resp.status_code}): {resp.text}"
            )
            return

        result = resp.json()
        data = result.get("data", {})

        file_info = {
            "download_url": data.get("downloadUrl", ""),
            "file_size": data.get("fileSize", 0),
            "report_title": payload["report_title"],
            "item_count": len(payload.get("data_items", [])),
        }

        yield self.create_json_message(file_info)
        yield self.create_text_message(
            f"报表已生成！标题: {payload['report_title']}, "
            f"数据项: {file_info['item_count']} 条, "
            f"大小: {data.get('fileSize', 0)} bytes"
        )
