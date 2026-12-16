import AnimatedEllipses from './AnimatedEllipses';
import { CSSProperties } from 'react';

type LoadingProps = {
  item?: string;
  style?: CSSProperties;
};

/**
 * Displays a simple loading message
 * @param props The component props
 * @param props.item Item being loaded (optional)
 * @param props.style custom style object (optional)
 */
const Loading = ({ item, style }: LoadingProps) => (
  <div className="text-secondary" style={style}>
    <i>
      Loading{item ? ` ${item}` : ''}
      <AnimatedEllipses />
    </i>
  </div>
);

export default Loading;
