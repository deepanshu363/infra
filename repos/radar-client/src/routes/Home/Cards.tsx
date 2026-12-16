import { WithChildrenProps } from '../Utility/WithChildrenProps';

export const Cards = ({ children }: WithChildrenProps) => (
  <div
    style={{
      display: 'flex',
      flexDirection: 'row',
      flexWrap: 'wrap',
      justifyContent: 'center',
      width: '90%',
      margin: 'auto',
    }}
  >
    {children}
  </div>
);
