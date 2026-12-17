#!/bin/sh
# 容器启动脚本：计算"今天第几次启动"，再启动 Java。
#
# 日志文件名：logs/<UTC 日期>-start-<N>-<切分编号>.log
# 在 logs 目录里找到今天已有的最大 N，加 1 后通过环境变量 LOG_START_NO 传给 logback-spring.xml。
set -e

LOG_DIR=/app/logs
mkdir -p "$LOG_DIR"

# 用 UTC 日期，和 Logback 文件名里的 %d 一致（容器的默认时区是 UTC）
TODAY=$(date -u +%F)

# 从 2026-12-17-start-3-0.log 这样的文件名里取出 3，找出最大值
LAST=$(ls "$LOG_DIR" 2>/dev/null \
  | sed -n "s/^${TODAY}-start-\([0-9]*\)-[0-9]*\.log$/\1/p" \
  | sort -n | tail -n 1)

export LOG_START_NO=$(( ${LAST:-0} + 1 ))
echo "Writing logs to $LOG_DIR/${TODAY}-start-${LOG_START_NO}-*.log"

# exec：用 Java 进程替换当前 shell，Java 成为容器的 1 号进程，
# docker stop 发出的停止信号能直接送到 Java，让 Spring 正常关闭
exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar "$@"
