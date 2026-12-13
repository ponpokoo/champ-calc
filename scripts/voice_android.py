"""Pack the trained 24-character CNN and search index for debug-only Android replay."""
import struct
import torch
from voice_lab import ALPHABET, BASE, Encoder, NAMES, OUT, P, ROOT, encode

model = Encoder("cnn")
model.load_state_dict(torch.load(OUT / "cnn.pt", weights_only=True, map_location="cpu"))
model.eval()
dest = ROOT / "app/src/debug/assets/voice/cnn.bin"
dest.parent.mkdir(parents=True, exist_ok=True)
with torch.no_grad(), dest.open("wb") as f:
    def floats(tensor):
        f.write(tensor.numpy().astype(">f4").tobytes())

    def string(value):
        data = value.encode("utf8")
        f.write(struct.pack(">H", len(data)))
        f.write(data)

    f.write(b"VC01")
    string("".join(ALPHABET[2:]))
    floats(model.emb.weight)
    for layer in model.filters:
        floats(layer.weight.transpose(1, 2))
        floats(layer.bias)
    floats(model.head.weight)
    floats(model.head.bias)
    f.write(struct.pack(">HH", len(P), len(NAMES)))
    for i, vector in enumerate(model(encode(BASE))):
        string(NAMES[i])
        string(BASE[i])
        f.write(bytes([i >= len(P) or P[i]["formType"] == "BASE"]))
        floats(vector)
    for q in ["あしれーむ", "あちれーぬ", "あしれーの"]:
        print(q, (model(encode([q])) @ model(encode(BASE)).T)[0, NAMES.index("アシレーヌ")].item())
print(dest, dest.stat().st_size)
