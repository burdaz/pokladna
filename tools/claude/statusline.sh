#!/usr/bin/env bash
# Status line pro Claude Code: model · effort · kontext · limity 5h/7d · cena session · čas.
# Data přicházejí jako JSON na stdin (https://code.claude.com/docs/en/statusline).
# Vyžaduje jq (macOS 15+ ho má v /usr/bin, jinak `brew install jq`).
input=$(cat)
j() { printf '%s' "$input" | jq -r "$1" 2>/dev/null; }

# barva podle procent: <50 zelená, <80 žlutá, jinak červená
color() {
  local p=${1%.*}; [ -z "$p" ] && p=0
  if   [ "$p" -ge 80 ]; then printf '\033[31m'
  elif [ "$p" -ge 50 ]; then printf '\033[33m'
  else printf '\033[32m'; fi
}
R=$'\033[0m'; D=$'\033[2m'

# epoch → HH:MM (macOS i Linux)
hhmm() { date -r "$1" +%H:%M 2>/dev/null || date -d "@$1" +%H:%M 2>/dev/null; }
# epoch → den a čas pro 7denní okno
ddhh() { date -r "$1" '+%-d.%-m. %H:%M' 2>/dev/null || date -d "@$1" '+%-d.%-m. %H:%M' 2>/dev/null; }

model=$(j '.model.display_name // .model.id // "?"')
effort=$(j '.effort.level // empty')
thinking=$(j 'if .thinking.enabled == true then "think" else empty end')

parts=("🤖 ${model}")
if [ -n "$effort" ]; then parts+=("effort ${effort}${thinking:+ +$thinking}")
elif [ -n "$thinking" ]; then parts+=("$thinking"); fi

# kontext
ctx=$(j '.context_window.used_percentage // empty')
in_tok=$(j '.context_window.total_input_tokens // 0')
size=$(j '.context_window.context_window_size // 0')
if [ -n "$ctx" ]; then
  k_in=$(( ${in_tok%.*} / 1000 )); k_sz=$(( ${size%.*} / 1000 ))
  parts+=("ctx $(color "$ctx")${ctx%.*}%${R} ${D}(${k_in}k/${k_sz}k)${R}")
fi

# limity předplatného (jen Pro/Max/Ultra, po první odpovědi)
f_pct=$(j '.rate_limits.five_hour.used_percentage // empty')
f_rst=$(j '.rate_limits.five_hour.resets_at // empty')
if [ -n "$f_pct" ]; then
  parts+=("5h $(color "$f_pct")${f_pct%.*}%${R}${f_rst:+ ${D}↻$(hhmm "$f_rst")${R}}")
fi
s_pct=$(j '.rate_limits.seven_day.used_percentage // empty')
s_rst=$(j '.rate_limits.seven_day.resets_at // empty')
if [ -n "$s_pct" ]; then
  parts+=("7d $(color "$s_pct")${s_pct%.*}%${R}${s_rst:+ ${D}↻$(ddhh "$s_rst")${R}}")
fi

# odhad ceny session (ceník API, nemusí odpovídat předplatnému) a doba běhu
cost=$(j '.cost.total_cost_usd // empty')
[ -n "$cost" ] && parts+=("$(printf '$%.2f' "$cost")")
dur=$(j '.cost.total_duration_ms // 0'); dur=${dur%.*}
if [ "$dur" -gt 0 ]; then
  m=$(( dur / 60000 )); h=$(( m / 60 ))
  if [ "$h" -gt 0 ]; then parts+=("${h}h$(( m % 60 ))m"); else parts+=("${m}m"); fi
fi

# agent / worktree, pokud běží
agent=$(j '.agent.name // empty');            [ -n "$agent" ] && parts+=("agent ${agent}")
wt=$(j '.workspace.git_worktree // empty');   [ -n "$wt" ] && parts+=("wt ${wt}")

out=""; for p in "${parts[@]}"; do out+="${out:+ ${D}·${R} }$p"; done
printf '%s\n' "$out"
