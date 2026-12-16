type TruncateProps = {
  children: string | null;
  size?: number;
};

export const Truncate = ({ children, size = 60 }: TruncateProps) => {
  if (!children || children.trim().length == 0) {
    return <em>N/A</em>;
  } else if (children.length < size) {
    return children;
  } else {
    return children.substring(0, size - 1) + '\u2026'; // horizonal ellipsis
  }
};
