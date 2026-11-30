#!/usr/bin/env python3
"""Race N clients for the same seat; exactly one order may succeed."""
import argparse
import json
import sys
import threading
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


def api(method, url, body=None, user=None, timeout=30):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header('Content-Type', 'application/json')
    if user is not None:
        req.add_header('X-User-Id', str(user))
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode())
        except Exception:
            return e.code, {}
    except Exception as e:
        return 0, {'error': repr(e)}


def seat_status(base, screening, seat):
    status, body = api('GET', f'{base}/api/seat-maps/{screening}')
    if status != 200:
        sys.exit(f'seat map failed: HTTP {status} {body}')
    return {x['seatId']: x['status'] for x in body['data']['seats']}.get(seat)


def first_available(base, screening):
    status, body = api('GET', f'{base}/api/seat-maps/{screening}')
    if status != 200:
        sys.exit(f'seat map failed: HTTP {status} {body}')
    for seat in body['data']['seats']:
        if seat['status'] == 'AVAILABLE':
            return seat['seatId']
    return None


def pick_screening(catalog, base):
    status, body = api('GET', f'{catalog}/api/screenings')
    if status != 200 or body.get('code') != 0:
        sys.exit(f'screening list failed: HTTP {status} {body}')
    threshold = datetime.now() + timedelta(minutes=6)
    for screening in body['data']:
        if datetime.fromisoformat(screening['startTime']) <= threshold:
            continue
        if first_available(base, screening['id']) is not None:
            return screening['id']
    sys.exit('no bookable screening with a free seat; create one in the admin console first')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--base', default='http://127.0.0.1:8083')
    parser.add_argument('--catalog', default='http://127.0.0.1:8082',
                        help='movie service used to auto-pick a future screening')
    parser.add_argument('--screening', type=int, help='default: first bookable future screening')
    parser.add_argument('--seat', type=int, help='default: first AVAILABLE seat')
    parser.add_argument('--threads', type=int, default=100)
    parser.add_argument('--user', type=int, default=2, help='X-User-Id sent to the order service')
    parser.add_argument('--keep', action='store_true', help='keep the winning order instead of cancelling it')
    args = parser.parse_args()

    if args.screening is None:
        args.screening = pick_screening(args.catalog, args.base)
    seat = args.seat if args.seat is not None else first_available(args.base, args.screening)
    if seat is None:
        sys.exit(f'no AVAILABLE seat on screening {args.screening}')
    current = seat_status(args.base, args.screening, seat)
    if current != 'AVAILABLE':
        sys.exit(f'seat {seat} is {current}; pick a free seat')
    print(f'target: screening={args.screening} seat={seat} threads={args.threads} user={args.user}')

    barrier = threading.Barrier(args.threads)
    results = []
    lock = threading.Lock()

    def worker(_):
        barrier.wait()
        result = api('POST', f'{args.base}/api/orders',
                     {'screeningId': args.screening, 'seatIds': [seat]}, user=args.user)
        with lock:
            results.append(result)

    started = time.time()
    with ThreadPoolExecutor(max_workers=args.threads) as pool:
        list(pool.map(worker, range(args.threads)))
    elapsed = time.time() - started

    ok, taken, other = [], [], []
    for status, body in results:
        if status == 200 and body.get('code') == 0:
            ok.append((status, body))
        elif status == 409 and body.get('code') == 20001:
            taken.append((status, body))
        else:
            other.append((status, body))

    print(f'elapsed: {elapsed:.2f}s')
    print(f'success: {len(ok)}  seat_taken: {len(taken)}  other: {len(other)}')
    for status, body in other[:5]:
        print(f'  unexpected: HTTP {status} code={body.get("code")} message={body.get("message")}')

    passed = len(ok) == 1 and len(taken) == args.threads - 1 and not other
    print('RESULT:', 'PASS' if passed else 'FAIL')

    if ok:
        winner = ok[0][1]['data']
        print(f'winner: {winner.get("orderNo")} status={winner.get("status")} seat={seat}')

        if not args.keep:
            status, body = api('POST', f'{args.base}/api/orders/{winner["orderNo"]}/cancel', user=args.user)
            print(f'cancel winner: HTTP {status} code={body.get("code")}')
            after = seat_status(args.base, args.screening, seat)
            print(f'seat after cancel: {after}')
            passed = passed and status == 200 and after == 'AVAILABLE'

    sys.exit(0 if passed else 1)


if __name__ == '__main__':
    main()
