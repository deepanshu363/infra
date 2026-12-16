import { WithChildrenAndStyleProps } from '../Utility/WithChildrenProps';

export const HorizontallyScrollable = ({ children, style }: WithChildrenAndStyleProps) => (
  <div style={{ overflowX: 'auto', display: 'flex', flexShrink: 0, width: '100%', ...style }}>
    {children}
  </div>
);
