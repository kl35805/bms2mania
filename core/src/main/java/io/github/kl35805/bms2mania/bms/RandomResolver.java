package io.github.kl35805.bms2mania.bms;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * {@code #RANDOM} 제어문을 해석해서, 선택된 분기의 줄만 남긴다.
 * <p>
 * 제어문은 헤더를 포함한 모든 명령을 바꿀 수 있으므로 {@link BmsParser}보다 먼저 실행한다.
 * 남긴 줄은 원래 줄 번호를 그대로 가지고 있어서, 이후 경고의 위치가 어긋나지 않는다.
 * <p>
 * 블록은 스택으로 관리한다. {@code #RANDOM}이 블록을 쌓고 {@code #ENDRANDOM}이 꺼내며,
 * {@code #IF}는 맨 위 블록의 값과 비교한다. {@code #ENDRANDOM}이 없어도 동작한다.
 * <ul>
 * <li>{@code #RANDOM} 밖의 {@code #IF} 블록은 내용을 무시하고 경고한다.</li>
 * <li>짝이 맞지 않는 제어문은 경고하고, 파일 끝에서 열린 블록은 자동으로 닫는다.</li>
 * <li>{@code #SWITCH} 계열은 지원하지 않으며, 해당 줄을 경고와 함께 버린다.</li>
 * </ul>
 */
public final class RandomResolver {

    /** 원래 줄 번호가 붙은 줄. */
    public record Line(int number, String text) {
    }

    /** 해석 결과. */
    public record Result(List<Line> lines, List<RandomSelection> selections, List<ParseWarning> warnings) {

        public Result {
            lines = List.copyOf(lines);
            selections = List.copyOf(selections);
            warnings = List.copyOf(warnings);
        }
    }

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private static final Set<String> UNSUPPORTED_COMMANDS = Set.of(
            "SWITCH", "SETSWITCH", "CASE", "SKIP", "DEF", "ENDSW");

    /** {@code #RANDOM} 블록 하나의 상태. */
    private static final class Block {

        /** 이 블록에서 쓰는 값. 건너뛰는 중에 만난 블록은 0이라 어떤 {@code #IF}와도 맞지 않는다. */
        final int value;

        /** {@code #RANDOM} 없이 나온 {@code #IF}를 위해 임시로 만든 블록인지. */
        final boolean implicit;

        boolean inIf;
        boolean branchActive;
        boolean chainMatched;
        boolean elseSeen;
        int ifLineNumber;
        String ifLine;

        Block(int value, boolean implicit) {
            this.value = value;
            this.implicit = implicit;
        }
    }

    private final RandomStrategy strategy;
    private final Deque<Block> blocks = new ArrayDeque<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<RandomSelection> selections = new ArrayList<>();
    private final List<ParseWarning> warnings = new ArrayList<>();

    private RandomResolver(RandomStrategy strategy) {
        this.strategy = strategy;
    }

    /**
     * 줄 목록에서 제어문을 해석한다.
     *
     * @param rawLines 원본 줄 목록 (첫 줄이 1행)
     * @param strategy {@code #RANDOM}의 값을 고르는 규칙
     */
    public static Result resolve(List<String> rawLines, RandomStrategy strategy) {
        Objects.requireNonNull(strategy, "strategy");
        RandomResolver resolver = new RandomResolver(strategy);
        for (int i = 0; i < rawLines.size(); i++) {
            resolver.accept(i + 1, rawLines.get(i));
        }
        resolver.finish();
        return new Result(resolver.lines, resolver.selections, resolver.warnings);
    }

    private void accept(int lineNumber, String rawLine) {
        String line = rawLine.strip();
        if (!line.startsWith("#")) {
            keep(lineNumber, rawLine);
            return;
        }
        String[] parts = WHITESPACE.split(line.substring(1), 2);
        String name = parts[0].toUpperCase(Locale.ROOT);
        String argument = parts.length > 1 ? parts[1].strip() : "";

        switch (name) {
            case "RANDOM" -> startBlock(lineNumber, line, argument, false);
            case "SETRANDOM" -> startBlock(lineNumber, line, argument, true);
            case "IF" -> startIf(lineNumber, line, argument);
            case "ELSEIF" -> elseIf(lineNumber, line, argument);
            case "ELSE" -> otherwise(lineNumber, line);
            case "ENDIF" -> endIf(lineNumber, line);
            case "ENDRANDOM" -> endBlock(lineNumber, line);
            default -> {
                if (UNSUPPORTED_COMMANDS.contains(name)) {
                    warn(lineNumber, line, "지원하지 않는 제어문");
                } else {
                    keep(lineNumber, rawLine);
                }
            }
        }
    }

    /** 지금 위치가 선택된 분기 안인지. 쌓인 블록 중 하나라도 선택되지 않은 분기 안이면 거짓이다. */
    private boolean isActive() {
        for (Block block : blocks) {
            if (block.inIf && !block.branchActive) {
                return false;
            }
        }
        return true;
    }

    private void keep(int lineNumber, String rawLine) {
        if (isActive()) {
            lines.add(new Line(lineNumber, rawLine));
        }
    }

    private void startBlock(int lineNumber, String line, String argument, boolean fixed) {
        int max = parsePositiveInt(argument);
        if (max < 1) {
            warn(lineNumber, line, "범위가 양의 정수가 아님, 1로 처리");
            max = 1;
        }
        int value = 0;
        if (isActive()) {
            value = fixed ? max : strategy.choose(max);
            if (value < 1 || value > max) {
                throw new IllegalStateException("strategy chose " + value + " out of 1.." + max);
            }
            selections.add(new RandomSelection(lineNumber, line, value));
        }
        blocks.push(new Block(value, false));
    }

    private void startIf(int lineNumber, String line, String argument) {
        if (blocks.isEmpty()) {
            warn(lineNumber, line, "#RANDOM 밖의 #IF, 내용 무시");
            blocks.push(new Block(0, true));
        }
        Block block = blocks.peek();
        if (block.inIf) {
            warn(block.ifLineNumber, block.ifLine, "#ENDIF 없음");
        }
        int target = parsePositiveInt(argument);
        if (target < 1) {
            warn(lineNumber, line, "#IF 값이 양의 정수가 아님");
        }
        block.inIf = true;
        block.elseSeen = false;
        block.branchActive = target >= 1 && target == block.value;
        block.chainMatched = block.branchActive;
        block.ifLineNumber = lineNumber;
        block.ifLine = line;
    }

    private void elseIf(int lineNumber, String line, String argument) {
        Block block = blocks.peek();
        if (block == null || !block.inIf) {
            warn(lineNumber, line, "#IF 없는 #ELSEIF");
            return;
        }
        if (block.elseSeen) {
            warn(lineNumber, line, "#ELSE 뒤의 #ELSEIF");
            block.branchActive = false;
            return;
        }
        int target = parsePositiveInt(argument);
        block.branchActive = !block.chainMatched && target >= 1 && target == block.value;
        block.chainMatched |= block.branchActive;
    }

    private void otherwise(int lineNumber, String line) {
        Block block = blocks.peek();
        if (block == null || !block.inIf) {
            warn(lineNumber, line, "#IF 없는 #ELSE");
            return;
        }
        if (block.elseSeen) {
            warn(lineNumber, line, "#ELSE가 두 번");
            block.branchActive = false;
            return;
        }
        block.elseSeen = true;
        block.branchActive = !block.chainMatched;
        block.chainMatched = true;
    }

    private void endIf(int lineNumber, String line) {
        Block block = blocks.peek();
        if (block == null || !block.inIf) {
            warn(lineNumber, line, "#IF 없는 #ENDIF");
            return;
        }
        block.inIf = false;
        if (block.implicit) {
            blocks.pop();
        }
    }

    private void endBlock(int lineNumber, String line) {
        while (!blocks.isEmpty() && blocks.peek().implicit) {
            Block orphan = blocks.pop();
            warn(orphan.ifLineNumber, orphan.ifLine, "#ENDIF 없음");
        }
        if (blocks.isEmpty()) {
            warn(lineNumber, line, "#RANDOM 없는 #ENDRANDOM");
            return;
        }
        Block block = blocks.pop();
        if (block.inIf) {
            warn(block.ifLineNumber, block.ifLine, "#ENDIF 없음");
        }
    }

    /** 파일 끝: 열린 {@code #IF}는 경고하고 닫는다. 열린 {@code #RANDOM}은 생략이 허용되므로 경고하지 않는다. */
    private void finish() {
        for (Block block : blocks) {
            if (block.inIf) {
                warn(block.ifLineNumber, block.ifLine, "#ENDIF 없음");
            }
        }
        blocks.clear();
    }

    /** 양의 정수가 아니면 0을 돌려준다. */
    private static int parsePositiveInt(String text) {
        try {
            return Math.max(Integer.parseInt(text), 0);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void warn(int lineNumber, String line, String reason) {
        warnings.add(new ParseWarning(lineNumber, line, reason));
    }
}
