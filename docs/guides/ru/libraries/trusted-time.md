# Trusted Time для Java-приложений

[English version](../../libraries/trusted-time.md)

Trusted Time продвигает подтверждённый интервал UTC по монотонному счётчику
Linux. Руководство относится к `io.github.xorex-lc:ioc-platform-trusted-time:0.3.0`.
[Запись о выпуске](../../../../.github/release-notes/ru/ioc-platform-trusted-time-0.3.0.md) охватывает Maven Central и GitHub Packages.
Нужна Java 21. POM библиотеки подключает JNA 5.19.1. Linux-адаптер использует
64-разрядный ABI x86-64 или AArch64, идентификатор загрузки и пространство имён
времени. Проверка конкретного ядра и установки остаётся за потребителем.

## Зависимость и первое наблюдение

```xml
<dependency>
  <groupId>io.github.xorex-lc</groupId>
  <artifactId>ioc-platform-trusted-time</artifactId>
  <version>0.3.0</version>
</dependency>
```

Пример использует фиксированное тестовое время. В реальной системе потребитель
проверяет источник UTC и передаёт интервал вместе с отметкой локального
монотонного счётчика для того же наблюдения. В примере каталог временный и
доступен только владельцу. Для восстановления после перезапуска используйте
постоянный закрытый каталог на локальной файловой системе.

```java
import com.iocextractor.platform.time.FileCheckpointStore;
import com.iocextractor.platform.time.LinuxElapsedClock;
import com.iocextractor.platform.time.TimeEvidence;
import com.iocextractor.platform.time.TimePolicy;
import com.iocextractor.platform.time.TrustedTime;

import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

public final class TrustedTimeExample {
    public static void main(String[] args) throws Exception {
        var state = Files.createTempDirectory("trusted-time-",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        var elapsed = new LinuxElapsedClock();
        var policy = new TimePolicy(Duration.ofSeconds(30), Duration.ofMinutes(5),
                Duration.ofMillis(100), Duration.ofSeconds(1), 50, 500);
        try {
            var clock = new TrustedTime(elapsed, Clock.systemUTC(), policy,
                    new FileCheckpointStore(state), false, "example-policy");
            try (clock) {
                var utc = Instant.parse("2026-01-01T00:00:00Z");
                long tick = elapsed.readNanos();
                if (!clock.confirm(new TimeEvidence(elapsed.basis(), tick,
                        utc.minusMillis(2), utc.plusMillis(2), "fixture"))) {
                    throw new IllegalStateException("Fixture evidence was rejected");
                }
                System.out.println(clock.observe().bounds().orElseThrow());
            }
        } finally {
            try (var files = Files.list(state)) {
                for (var file : files.toList()) {
                    Files.delete(file);
                }
            }
            Files.delete(state);
        }
    }
}
```

## Доступность и восстановление

- Используйте `observe()`, когда операции важны точность, возраст и источник.
  Если интервал UTC недоступен, отложите зависящие от него операции.
- Конструктор с идентификатором политики восстанавливает пригодную контрольную
  точку после штатной остановки в той же загрузке и пространстве имён времени.
  После аварийной остановки или смены политики нужно наблюдение, сделанное
  после открытия часов.
- Потребитель отвечает за проверку наблюдений, допуск оператора к восстановлению,
  транзакции приложения и сохранённый порог прогресса. Для `FileCheckpointStore`
  используйте выделенный каталог с одним владельцем.

Точки входа описаны в [модуле библиотеки](../../../../platform/platform-trusted-time/README.md).
Настройка хоста для IOC описана в [руководстве по конфигурации](../configuration.md#наблюдения-времени-от-хоста).
