"""Сетка лица для съёмки масок. На виртуальном телефоне ML Kit не работает, поэтому ту же модель Google считает компьютер, а рисует маску само приложение."""
import socketserver, struct, sys, time
import numpy as np, mediapipe as mp
from mediapipe.tasks import python as T
from mediapipe.tasks.python import vision as V

FACE = V.FaceLandmarker.create_from_options(V.FaceLandmarkerOptions(base_options=T.BaseOptions(model_asset_path=sys.argv[1]), num_faces=1)); count = 0

def find(a):
    h, w = a.shape[:2]; r = FACE.detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=a[..., :3].copy()))
    return [np.array([(p.x * w, p.y * h, p.z * w) for p in f[:468]], '>f4') for f in r.face_landmarks]

class Ask(socketserver.StreamRequestHandler):
    def handle(self):
        global count
        while len(head := self.rfile.read(8)) == 8:
            w, h = struct.unpack('>2i', head); t = time.time(); faces = find(np.frombuffer(self.rfile.read(w * h * 4), 'u1').reshape(h, w, 4))
            if count < 12: print('лицо', w, h, len(faces), round(time.time() - t, 3), flush=True)
            count += 1; self.wfile.write(struct.pack('>i', len(faces)) + b''.join(f.tobytes() for f in faces)); self.wfile.flush()

if __name__ == '__main__':
    socketserver.TCPServer.allow_reuse_address = True
    find(np.zeros((300, 300, 4), 'u1'))
    with socketserver.TCPServer(('127.0.0.1', 9777), Ask) as s: print('готов', flush=True); s.serve_forever()
