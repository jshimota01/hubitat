#!/usr/bin/env python3
"""Kasa LAN discovery diagnostic for Synology NAS (Python 3, stdlib only).

Replays the exact UDP discovery payloads embedded in Kasa-TPLink Device Manager
v0.3.3_fixed: legacy XOR get_sysinfo and secure/KLAP RSA discovery.

This script tests every CSV target IP against ALL three UDP ports individually.
It does not authenticate to devices, issue control commands, change settings,
or contact TP-Link cloud services. It records raw responses for later analysis.
"""
import argparse
import csv
import datetime as dt
import json
import os
import socket
import sys
import time
from pathlib import Path

# Exact payloads copied from v0.3.3_fixed.groovy.
XOR_DISCOVERY_HEX = (
    "d0"  # placeholder overwritten below from Groovy-compatible XOR encoder
)
SECURE_DISCOVERY_HEX = (
    "0200000101e51100095c11706d6f58577b22706172616d73223a7b227273615f6b6579223a222d2d2d2d2d424547494e205055424c4943204b45592d2d2d2d2d5c6e4d494942496a414e42676b71686b6947397730424151454641414f43415138414d49494243674b43415145416d684655445279687367797073467936576c4d385c6e54646154397a61586133586a3042712f4d6f484971696d586e2b736b4e48584d525a6550564134627532416257386d79744a5033445073665173795679536e355c6e6f425841674d303149674d4f46736350316258367679784d523871614b33746e466361665a4653684d79536e31752f564f2f47474f795436507459716f384e315c6e44714d77373563334b5a4952387a4c71516f744657747239543337536e50754a7051555a7055376679574b676377716e7338785a657a78734e6a6465534171765c6e3167574e75436a5356686d437931564d49514942576d616a37414c47544971596a5442376d645348562f2b614a32564467424c6d7770344c7131664c4f6a466f5c6e33737241683144744a6b537376376a624f584d51695666453873764b6877586177717661546b5658382f7a4f44592b2f64684f5374694a4e6c466556636c35585c6e4a514944415141425c6e2d2d2d2d2d454e44205055424c4943204b45592d2d2d2d2d5c6e227d7d"
)

PORTS = (9999, 20002, 20004)
XOR_PLAIN = b'{"system":{"get_sysinfo":{}}}'

def xor_encrypt(data: bytes) -> bytes:
    key = 0xAB
    out = bytearray()
    for b in data:
        value = b ^ key
        key = value
        out.append(value)
    return bytes(out)

def xor_decrypt(data: bytes) -> bytes:
    key = 0xAB
    out = bytearray()
    for b in data:
        out.append(b ^ key)
        key = b
    return bytes(out)

XOR_PACKET = xor_encrypt(XOR_PLAIN)

def parse_response(port: int, data: bytes):
    result = {"response_bytes": len(data), "response_hex": data.hex()}
    try:
        if port == 9999:
            plain = xor_decrypt(data)
            result["decoded_text"] = plain.decode("utf-8", "replace")
            try:
                obj = json.loads(plain.decode("utf-8"))
                result["json"] = obj
                info = obj.get("system", {}).get("get_sysinfo", {})
                result["device_alias"] = info.get("alias")
                result["model"] = info.get("model")
                result["mac"] = info.get("mic_mac") or info.get("mac")
                result["hw_ver"] = info.get("hw_ver")
                result["sw_ver"] = info.get("sw_ver")
            except Exception as exc:
                result["json_error"] = str(exc)
        else:
            # v0.3.3 parseUdp(secure) discards the first 16 bytes then parses JSON.
            payload = data[16:]
            result["decoded_text"] = payload.decode("utf-8", "replace")
            try:
                obj = json.loads(payload.decode("utf-8"))
                result["json"] = obj
                r = obj.get("result", {})
                scheme = r.get("mgt_encrypt_schm", {})
                result["device_alias"] = r.get("nickname") or r.get("alias")
                result["model"] = r.get("device_model")
                result["mac"] = r.get("mac")
                result["device_type"] = r.get("device_type")
                result["encrypt_type"] = scheme.get("encrypt_type")
                result["http_port"] = scheme.get("http_port")
                result["is_support_https"] = scheme.get("is_support_https")
            except Exception as exc:
                result["json_error"] = str(exc)
    except Exception as exc:
        result["decode_error"] = str(exc)
    return result

def load_targets(csv_path: Path):
    targets = []
    with csv_path.open(newline="", encoding="utf-8-sig") as f:
        for row in csv.DictReader(f):
            ip = (row.get("IP Address") or row.get("ip") or "").strip()
            if not ip:
                continue
            targets.append({
                "ip": ip,
                "name": (row.get("Device Name") or row.get("name") or "").strip(),
                "model_expected": (row.get("Model Label") or row.get("model") or "").strip(),
                "protocol_assumed": (row.get("Assigned Protocol") or row.get("protocol") or "").strip(),
                "mac_expected": (row.get("MAC Address") or row.get("MAC") or row.get("mac") or "").strip(),
                "kasa_app_hardware_version": (row.get("app hardware version value") or "").strip(),
                "kasa_app_firmware_version": (row.get("app firmware value") or "").strip(),
            })
    return targets

def probe(ip: str, port: int, packet: bytes, timeout: float, retries: int):
    attempts = []
    for attempt in range(1, retries + 1):
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.settimeout(timeout)
        started = time.monotonic()
        record = {"attempt": attempt, "target": ip, "port": port}
        try:
            sock.sendto(packet, (ip, port))
            record["sent"] = True
            record["local_socket"] = sock.getsockname()
            try:
                data, addr = sock.recvfrom(65535)
                record["response_received"] = True
                record["source_ip"] = addr[0]
                record["source_port"] = addr[1]
                record["elapsed_ms"] = round((time.monotonic() - started) * 1000, 1)
                record.update(parse_response(port, data))
                attempts.append(record)
                break
            except socket.timeout:
                record["response_received"] = False
                record["elapsed_ms"] = round((time.monotonic() - started) * 1000, 1)
                record["result"] = "timeout"
        except OSError as exc:
            record["sent"] = False
            record["error"] = f"{type(exc).__name__}: {exc}"
            record["elapsed_ms"] = round((time.monotonic() - started) * 1000, 1)
        finally:
            sock.close()
        attempts.append(record)
    return attempts

def main():
    ap = argparse.ArgumentParser(description="Replay Kasa Manager v0.3.3 UDP discovery packets against known devices.")
    ap.add_argument(
        "--csv",
        default="TPLink_Kasa_Inventory_Assumed_Protocols_v2.csv",
        help="Known-device inventory CSV (defaults to the current v2 inventory)",
    )
    ap.add_argument("--timeout", type=float, default=1.5, help="Seconds to wait per target/port attempt (default 1.5)")
    ap.add_argument("--retries", type=int, default=1, help="Attempts per target/port (default 1)")
    ap.add_argument("--output-dir", default="kasa-diagnostics", help="Directory for timestamped JSONL and CSV output")
    args = ap.parse_args()

    csv_path = Path(args.csv).expanduser()
    if not csv_path.is_file():
        print(f"ERROR: inventory CSV not found: {csv_path}", file=sys.stderr)
        print(
            "Copy TPLink_Kasa_Inventory_Assumed_Protocols_v2.csv into this directory "
            "or pass --csv '/path/to/your inventory.csv'",
            file=sys.stderr,
        )
        return 2
    targets = load_targets(csv_path)
    if not targets:
        print("ERROR: no IP targets found in CSV", file=sys.stderr)
        return 2

    outdir = Path(args.output_dir).expanduser()
    outdir.mkdir(parents=True, exist_ok=True)
    stamp = dt.datetime.now().astimezone().strftime("%Y%m%d_%H%M%S_%z")
    jsonl_path = outdir / f"kasa_udp_diagnostic_{stamp}.jsonl"
    csv_out_path = outdir / f"kasa_udp_summary_{stamp}.csv"

    print(f"Kasa LAN UDP diagnostic | targets={len(targets)} | ports={','.join(map(str, PORTS))}")
    print(f"Source inventory: {csv_path.resolve()}")
    print("Sending each protocol packet separately to each known IP. No broadcast, no device changes.")
    print(f"XOR packet bytes={len(XOR_PACKET)}; secure discovery packet bytes={len(bytes.fromhex(SECURE_DISCOVERY_HEX))}")

    rows = []
    with jsonl_path.open("w", encoding="utf-8") as jf:
        for idx, target in enumerate(targets, 1):
            for port in PORTS:
                packet = XOR_PACKET if port == 9999 else bytes.fromhex(SECURE_DISCOVERY_HEX)
                attempts = probe(target["ip"], port, packet, args.timeout, args.retries)
                got = next((a for a in attempts if a.get("response_received")), None)
                row = {
                    **target,
                    "port_tested": port,
                    "protocol_tested": "XOR" if port == 9999 else "secure/KLAP discovery",
                    "sent": any(a.get("sent") for a in attempts),
                    "response_received": got is not None,
                    "source_ip": got.get("source_ip", "") if got else "",
                    "source_port": got.get("source_port", "") if got else "",
                    "response_bytes": got.get("response_bytes", "") if got else "",
                    "device_alias": got.get("device_alias", "") if got else "",
                    "reported_model": got.get("model", "") if got else "",
                    "reported_mac": got.get("mac", "") if got else "",
                    "kasa_app_hardware_version": target["kasa_app_hardware_version"],
                    "kasa_app_firmware_version": target["kasa_app_firmware_version"],
                    "device_type": got.get("device_type", "") if got else "",
                    "encrypt_type": got.get("encrypt_type", "") if got else "",
                    "http_port": got.get("http_port", "") if got else "",
                    "json_error": got.get("json_error", "") if got else "",
                    "attempts": len(attempts),
                }
                rows.append(row)
                for attempt in attempts:
                    jf.write(json.dumps({"target_name": target["name"], **attempt}, ensure_ascii=False) + "\n")
                state = "RESPONSE" if got else ("SEND_ERROR" if not row["sent"] else "NO_RESPONSE")
                detail = f"{row['device_alias'] or row['reported_model'] or ''} {row['reported_mac'] or ''}".strip()
                print(f"[{idx:02d}/{len(targets):02d}] {target['ip']} UDP/{port}: {state}" + (f" | {detail}" if detail else ""))

    fields = list(rows[0].keys())
    with csv_out_path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)

    print("\nSummary by port:")
    for port in PORTS:
        subset = [r for r in rows if r["port_tested"] == port]
        found = [r for r in subset if r["response_received"]]
        print(f"  UDP/{port}: {len(found)}/{len(subset)} responded")
    print(f"\nDetailed raw log: {jsonl_path.resolve()}")
    print(f"CSV summary:      {csv_out_path.resolve()}")
    print("Note: UDP response does not prove authenticated control. KLAP HTTP handshake/authentication is a separate next test.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
