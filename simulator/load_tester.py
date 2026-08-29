import requests
import time
import argparse
import random
import uuid
import threading

def worker(mode, url, client_id):
    while True:
        if mode == "normal":
            # Normal traffic: random intervals
            time.sleep(random.uniform(0.5, 2.0))
        elif mode == "bot_attack":
            # Bot attack: rapid, consistent intervals
            time.sleep(0.01)
            
        try:
            response = requests.get(f"{url}?clientId={client_id}&algorithm=sliding")
            status = "ALLOWED" if response.status_code == 200 else "REJECTED"
            print(f"[{status}] Client: {client_id} | Code: {response.status_code}")
        except Exception as e:
            print(f"Error: {e}")
            time.sleep(1)

def main():
    parser = argparse.ArgumentParser(description="Sentinel Load Tester")
    parser.add_argument("--mode", choices=["normal", "bot_attack"], default="normal")
    parser.add_argument("--url", default="http://localhost:8080/check")
    parser.add_argument("--threads", type=int, default=1)
    
    args = parser.parse_args()
    
    print(f"Starting load test in {args.mode.upper()} mode with {args.threads} threads...")
    
    threads = []
    for i in range(args.threads):
        client_id = f"client_{i}_{uuid.uuid4().hex[:6]}"
        t = threading.Thread(target=worker, args=(args.mode, args.url, client_id))
        t.daemon = True
        t.start()
        threads.append(t)
        
    try:
        while True:
            time.sleep(1)
    except KeyboardInterrupt:
        print("Stopping load tester.")

if __name__ == "__main__":
    main()
