import { WIDTH } from '../../styles/sizes';
import { WithChildrenProps } from '../Utility/WithChildrenProps';

export const Card = ({ children }: WithChildrenProps) => (
  <div
    className="border border-gray"
    style={{
      margin: 20,
      borderRadius: 8,
      boxShadow: '0 3px 6px rgba(0, 0, 0, 0.23)',
      flexGrow: 1,
      flexBasis: 0,
      minWidth: WIDTH.regular,
      display: 'flex',
      flexDirection: 'column',
      justifyContent: 'space-between',
    }}
  >
    {children}
  </div>
);
