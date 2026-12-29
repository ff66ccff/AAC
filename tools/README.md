# mcclasspath

用 Python 3.13（Windows）运行：

```text
python tools/mcclasspath.py --version-json <path/to/1.8.9.json> --libraries-dir <.../libraries> --client-jar <.../1.8.9.jar> --out <classpath.txt> --os windows --arch x86_64
python tools/mcclasspath.py --version-json <path/to/1.8.9.json> --libraries-dir <.../libraries> --out <classpath.txt> --use-downloads-path --extra <extra.jar>
python tools/mcclasspath.py --version-json <path/to/1.8.9.json> --libraries-dir <.../libraries> --client-jar <.../1.8.9.jar> --out <classpath.txt> --strict
```

输出示例：

```text
C:\\minecraft\\libraries\\com\\example\\demo\\1.0\\demo-1.0.jar
# natives C:\\minecraft\\libraries\\com\\example\\native\\1.0\\native-1.0-natives-windows-64.jar
C:\\minecraft\\versions\\1.8.9\\1.8.9.jar
C:\\minecraft\\extra.jar
```

测试命令：

```text
python -m unittest tests/test_mcclasspath.py
```
