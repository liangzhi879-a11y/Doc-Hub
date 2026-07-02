from typing import Any
import requests

from dify_plugin import ToolProvider
from dify_plugin.errors.tool import ToolProviderCredentialValidationError


class DocHubProvider(ToolProvider):
    def _validate_credentials(self, credentials: dict[str, Any]) -> None:
        """
        Validate credentials by calling the templates/options endpoint.
        Raises ToolProviderCredentialValidationError if the API key or base URL is invalid.
        """
        base_url = credentials.get("base_url", "http://localhost:8080").rstrip("/")
        api_key = credentials.get("api_key", "")

        try:
            resp = requests.get(
                f"{base_url}/api/v1/templates/options",
                headers={"X-API-Key": api_key},
                timeout=10,
            )
            if resp.status_code == 401:
                raise ToolProviderCredentialValidationError(
                    "API Key 无效，请检查密钥是否正确"
                )
            if resp.status_code == 404:
                raise ToolProviderCredentialValidationError(
                    f"无法连接到 DocHub 服务 ({base_url})，请检查服务地址"
                )
            resp.raise_for_status()
        except requests.exceptions.ConnectionError:
            raise ToolProviderCredentialValidationError(
                f"无法连接到 {base_url}，请确认 DocHub 服务已启动且地址正确"
            )
        except requests.exceptions.Timeout:
            raise ToolProviderCredentialValidationError(
                f"连接 {base_url} 超时，请检查网络和服务状态"
            )
        except Exception as e:
            raise ToolProviderCredentialValidationError(str(e))
