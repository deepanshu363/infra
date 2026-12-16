import { WithChildrenAndStyleProps } from '../../Utility/WithChildrenProps';

export const Grid = ({ children, style }: WithChildrenAndStyleProps) => (
  <div
    style={{
      display: 'flex',
      flexWrap: 'wrap',
      marginTop: 7,
      marginBottom: 15,
      ...style,
    }}
  >
    {children}
  </div>
);
