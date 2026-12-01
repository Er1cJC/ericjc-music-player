"""调用 pymss CLI 分离人声与伴奏。

用法：
    python pymss_separate.py <model> <model_dir> <input> <output_dir> <mp3_bitrate>

<input> 可以是单个音频文件，也可以是文件夹（批量处理时一次加载模型处理多首）。
"""

import sys

from pymss.cli import main as pymss_main


def run() -> int:
    if len(sys.argv) < 6:
        print("usage: pymss_separate.py <model> <model_dir> <input> <output_dir> <bitrate>", file=sys.stderr)
        return 2

    model, model_dir, input_audio, output_dir, bitrate = sys.argv[1:6]

    sys.argv = [
        "pymss",
        "infer",
        model,
        "--model-dir",
        model_dir,
        "-i",
        input_audio,
        "-o",
        output_dir,
        "--format",
        "mp3",
        "--mp3-bit-rate",
        bitrate,
        "--device",
        "cuda",
    ]
    return pymss_main()


if __name__ == "__main__":
    sys.exit(run())
