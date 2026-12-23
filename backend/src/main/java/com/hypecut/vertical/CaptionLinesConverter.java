package com.hypecut.vertical;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Caption lines as text in one column: start TAB end TAB text (TAB start of each word, if known), one per line. */
@Converter
class CaptionLinesConverter implements AttributeConverter<List<CaptionLine>, String> {

    @Override
    public String convertToDatabaseColumn(List<CaptionLine> lines) {
        return lines == null ? null : lines.stream()
                .map(l -> l.start() + "\t" + l.end() + "\t" + l.text().replaceAll("\\p{Cntrl}+", " ")
                        + (l.words() == null ? "" : "\t" + l.words().stream().map(String::valueOf).collect(Collectors.joining(","))))
                .collect(Collectors.joining("\n"));
    }

    @Override
    public List<CaptionLine> convertToEntityAttribute(String column) {
        return column == null ? null : column.lines()
                .map(line -> line.split("\t", 4))
                .map(part -> new CaptionLine(Double.parseDouble(part[0]), Double.parseDouble(part[1]), part[2],
                        part.length < 4 ? null : Arrays.stream(part[3].split(",")).filter(w -> !w.isEmpty()).map(Double::valueOf).toList()))
                .toList();
    }
}
