#!/usr/bin/env python3
"""
DocHub 性能压测脚本。
验证 NFR-01（性能）、NFR-02（并发）、NFR-03（可靠性）。

用法：
    python perf_test.py --base-url http://localhost:8080 --api-key YOUR_KEY --template-id TPL_ID --concurrency 100

依赖：
    pip install requests concurrent-futures
"""

import argparse
import json
import statistics
import sys
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from urllib.request import Request, urlopen
from urllib.error import URLError, HTTPError


def generate_request(template_id, output_format="docx"):
    """生成请求体。"""
    return json.dumps({
        "templateId": template_id,
        "outputFormat": output_format,
        "async": False,
        "dataJson": {
            "name": "性能测试用户",
            "date": "2026-06-17",
            "amount": 9999.99,
            "party_a": "测试甲方公司",
            "party_b": "测试乙方公司",
            "title": "性能测试报表",
            "period": "2026-Q2"
        }
    }).encode("utf-8")


def single_request(base_url, api_key, template_id, output_format):
    """执行单次生成请求，返回 (耗时秒, 是否成功, 错误信息)。"""
    url = f"{base_url}/api/v1/generate"
    headers = {
        "X-API-Key": api_key,
        "Content-Type": "application/json"
    }
    data = generate_request(template_id, output_format)

    start = time.time()
    try:
        req = Request(url, data=data, headers=headers, method="POST")
        with urlopen(req, timeout=60) as resp:
            body = resp.read().decode("utf-8")
            elapsed = time.time() - start
            if resp.status == 200:
                return elapsed, True, None
            else:
                return elapsed, False, f"HTTP {resp.status}: {body[:200]}"
    except HTTPError as e:
        elapsed = time.time() - start
        return elapsed, False, f"HTTP {e.code}: {e.reason}"
    except URLError as e:
        elapsed = time.time() - start
        return elapsed, False, f"URL Error: {e.reason}"
    except Exception as e:
        elapsed = time.time() - start
        return elapsed, False, str(e)


def run_concurrent_test(base_url, api_key, template_id, concurrency, total_requests, output_format):
    """执行并发压测。"""
    print(f"\n{'='*60}")
    print(f"DocHub 性能压测")
    print(f"{'='*60}")
    print(f"目标地址: {base_url}")
    print(f"模板 ID: {template_id}")
    print(f"输出格式: {output_format}")
    print(f"并发数: {concurrency}")
    print(f"总请求数: {total_requests}")
    print(f"{'='*60}\n")

    results = []
    start_time = time.time()

    with ThreadPoolExecutor(max_workers=concurrency) as executor:
        futures = [
            executor.submit(single_request, base_url, api_key, template_id, output_format)
            for _ in range(total_requests)
        ]

        for i, future in enumerate(as_completed(futures), 1):
            elapsed, success, error = future.result()
            results.append((elapsed, success, error))
            if i % 10 == 0:
                print(f"  进度: {i}/{total_requests} ({i*100//total_requests}%)")

    total_time = time.time() - start_time

    # 统计
    successes = [r for r in results if r[1]]
    failures = [r for r in results if not r[1]]
    durations = [r[0] for r in successes]

    print(f"\n{'='*60}")
    print(f"压测结果")
    print(f"{'='*60}")
    print(f"总请求数: {total_requests}")
    print(f"成功: {len(successes)} ({len(successes)*100//total_requests}%)")
    print(f"失败: {len(failures)} ({len(failures)*100//total_requests}%)")
    print(f"总耗时: {total_time:.2f}s")
    print(f"吞吐量: {total_requests/total_time:.2f} req/s")
    print()

    if durations:
        print(f"响应时间统计（成功请求）:")
        print(f"  平均: {statistics.mean(durations):.3f}s")
        print(f"  中位数: {statistics.median(durations):.3f}s")
        print(f"  最小: {min(durations):.3f}s")
        print(f"  最大: {max(durations):.3f}s")
        if len(durations) > 1:
            print(f"  标准差: {statistics.stdev(durations):.3f}s")

        # 分位数
        sorted_durations = sorted(durations)
        p90 = sorted_durations[int(len(sorted_durations) * 0.9)]
        p95 = sorted_durations[int(len(sorted_durations) * 0.95)]
        p99 = sorted_durations[int(len(sorted_durations) * 0.99)]
        print(f"  P90: {p90:.3f}s")
        print(f"  P95: {p95:.3f}s")
        print(f"  P99: {p99:.3f}s")

    # NFR 验证
    print(f"\n{'='*60}")
    print(f"NFR 验证")
    print(f"{'='*60}")
    avg_duration = statistics.mean(durations) if durations else float('inf')
    nfr_01_pass = avg_duration <= 5.0
    nfr_02_pass = len(failures) / total_requests < 0.01  # 错误率 < 1%
    nfr_03_pass = len(successes) / total_requests >= 0.99  # 成功率 >= 99%

    print(f"NFR-01 性能（平均 ≤5s）: {'PASS' if nfr_01_pass else 'FAIL'} ({avg_duration:.3f}s)")
    print(f"NFR-02 并发（错误率 <1%）: {'PASS' if nfr_02_pass else 'FAIL'} ({len(failures)*100/total_requests:.1f}%)")
    print(f"NFR-03 可靠性（成功率 ≥99%）: {'PASS' if nfr_03_pass else 'FAIL'} ({len(successes)*100/total_requests:.1f}%)")

    # 失败详情
    if failures:
        print(f"\n{'='*60}")
        print(f"失败请求详情（前 10 条）")
        print(f"{'='*60}")
        for i, (elapsed, success, error) in enumerate(failures[:10], 1):
            print(f"  {i}. 耗时={elapsed:.3f}s 错误={error}")

    return 0 if (nfr_01_pass and nfr_02_pass and nfr_03_pass) else 1


def main():
    parser = argparse.ArgumentParser(description="DocHub 性能压测脚本")
    parser.add_argument("--base-url", default="http://localhost:8080", help="DocHub 服务地址")
    parser.add_argument("--api-key", required=True, help="API Key")
    parser.add_argument("--template-id", required=True, help="测试模板 ID")
    parser.add_argument("--concurrency", type=int, default=100, help="并发数（默认 100）")
    parser.add_argument("--total-requests", type=int, default=100, help="总请求数（默认 100）")
    parser.add_argument("--output-format", default="docx", choices=["docx", "xlsx", "pdf"], help="输出格式")

    args = parser.parse_args()

    exit_code = run_concurrent_test(
        args.base_url, args.api_key, args.template_id,
        args.concurrency, args.total_requests, args.output_format
    )
    sys.exit(exit_code)


if __name__ == "__main__":
    main()
