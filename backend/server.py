"""校园设备巡检教学后端（扩展多教室与空教室支持，无第三方依赖）。
Android 模拟器访问 http://10.0.2.2:8765。
"""
import argparse
import json
import threading
import time
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

lock = threading.Lock()
seen = set()

ROOM_CATALOG = {
    'A203': [
        ('A203-T001', '实验台电源', 'A203 第1巡检点', '已完成'),
        ('A203-T002', '通风设备', 'A203 第2巡检点', '待巡检'),
        ('A203-T003', '消防应急照明', 'A203 第3巡检点', '待巡检'),
        ('A203-T004', '实验室温湿度传感器', 'A203 第4巡检点', '已完成'),
        ('A203-T005', '东侧实验台多功能供电控制设备及安全保护模块', 'A203 第5巡检点', '待巡检'),
        ('A203-T006', '门窗状态传感器', 'A203 第6巡检点', '待巡检'),
        ('A203-T007', '网络交换机', 'A203 第7巡检点', '已完成'),
        ('A203-T008', '灭火器', 'A203 第8巡检点', '待巡检'),
    ],
    'A204': [
        ('A204-T001', '投影仪', 'A204 讲台上方', '已完成'),
        ('A204-T002', '空调机组', 'A204 东南角', '待巡检'),
    ],
    'B305': [
        ('B305-T001', '高清激光投影仪', 'B305 多媒体讲台', '待巡检'),
        ('B305-T002', '总配电箱供电模块', 'B305 北墙配电柜', '待巡检'),
        ('B305-T003', '干粉灭火器', 'B305 门口消防角', '待巡检'),
        ('B305-T004', '中央空调与新风传感器', 'B305 走廊控制端', '待巡检'),
        ('B305-T005', '核心接入网络交换机', 'B305 机柜 1U', '已完成'),
    ],
    'C102': [
        ('C102-T001', '稳压实验台电源', 'C102 东区 1 号桌', '待巡检'),
        ('C102-T002', '气体与温湿度传感器', 'C102 通风橱旁', '待巡检'),
        ('C102-T003', '消防应急照明灯', 'C102 安全出口', '已完成'),
        ('C102-T004', '强排风通风设备', 'C102 西侧风道', '待巡检'),
    ],
    'A205': [],
}


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        url = urlsplit(self.path)
        args = {k: v[0] for k, v in parse_qs(url.query).items()}
        room = args.get('room', 'A203').strip().upper()
        scenario = args.get('scenario', 'normal')
        key = args.get('key', '')
        status = 200
        data = {'room': room, 'tasks': []}

        if url.path == '/health':
            data = {'status': 'ok', 'rooms': list(ROOM_CATALOG.keys())}
        elif url.path != '/api/tasks':
            status, data = 404, {'error': 'not found'}
        else:
            # 模拟网络耗时，slow 用于取消查询与离开页面测试
            time.sleep(6 if scenario == 'slow' else 0.5)
            with lock:
                first_retry = key not in seen
                if scenario == 'retry':
                    seen.add(key)
            if scenario == 'error' or (scenario == 'retry' and first_retry):
                status, data = 500, {'error': '教学用服务器错误，请重试'}
            elif scenario == 'malformed':
                data = {'room': room, 'tasks': [{'id': 'broken'}]}
            elif scenario != 'empty':
                items = ROOM_CATALOG.get(room, [])
                data['tasks'] = [
                    {
                        'id': item_id,
                        'deviceName': name,
                        'location': loc,
                        'status': task_status,
                    }
                    for item_id, name, loc, task_status in items
                ]

        body = json.dumps(data, ensure_ascii=False).encode('utf-8')
        try:
            self.send_response(status)
            self.send_header('Content-Type', 'application/json; charset=utf-8')
            self.send_header('Content-Length', str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            result = 'sent'
        except (BrokenPipeError, ConnectionResetError, ConnectionAbortedError):
            result = 'client_disconnected'
        print(
            json.dumps(
                {
                    'time': datetime.now(timezone.utc).isoformat(),
                    'path': url.path,
                    'room': room,
                    'scenario': scenario,
                    'key': key,
                    'status': status,
                    'result': result,
                },
                ensure_ascii=False,
            ),
            flush=True,
        )


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--port', type=int, default=8765)
    parser.add_argument('--bind', default='127.0.0.1')
    options = parser.parse_args()
    print(f'Teaching server http://{options.bind}:{options.port}', flush=True)
    ThreadingHTTPServer((options.bind, options.port), Handler).serve_forever()
