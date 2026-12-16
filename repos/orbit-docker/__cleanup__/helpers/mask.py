def mask_by_patterns(series, patterns):
    mask = None
    for pattern in patterns:
        if mask is None:
            mask = series.str.contains(pattern)
        else:
            mask |= series.str.contains(pattern)
    return mask
