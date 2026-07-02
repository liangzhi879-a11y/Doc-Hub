from collections.abc import Generator
from typing import Any

import requests

from dify_plugin import Tool
from dify_plugin.entities.tool import ToolInvokeMessage


class GenerateContractTool(Tool):
    def _invoke(self, tool_parameters: dict[str, Any]) -> Generator[ToolInvokeMessage]:
        base_url = self.runtime.credentials.get("base_url", "http://localhost:8080").rstrip("/")
        api_key = self.runtime.credentials.get("api_key", "")

        payload = {
            "party_a": tool_parameters.get("party_a", ""),
            "party_b": tool_parameters.get("party_b", ""),
            "amount": tool_parameters.get("amount", 0),
        }

        if "sign_date" in tool_parameters and tool_parameters["sign_date"]:
            payload["sign_date"] = tool_parameters["sign_date"]
        if "contract_subject" in tool_parameters and tool_parameters["contract_subject"]:
            payload["contract_subject"] = tool_parameters["contract_subject"]
        if "output_format" in tool_parameters:
            payload["output_format"] = tool_parameters["output_format"]

        resp = requests.post(
            f"{base_url}/api/v1/scenarios/contract",
            headers={
                "Content-Type": "application/json",
                "X-API-Key": api_key,
            },
            json=payload,
            timeout=60,
        )

        if resp.status_code != 200:
            yield self.create_text_message(
                f"合同生成失败 (HTTP {resp.status_code}): {resp.text}"
            )
            return

        result = resp.json()
        data = result.get("data", {})

        file_info = {
            "download_url": data.get("downloadUrl", ""),
            "file_size": data.get("fileSize", 0),
            "party_a": payload["party_a"],
            "party_b": payload["party_b"],
        }

        yield self.create_json_message(file_info)
        yield self.create_text_message(
            f"合同已生成！{payload['party_a']} 与 {payload['party_b']} 的合同，"
            f"大小: {data.get('fileSize', 0)} bytes"
        )
