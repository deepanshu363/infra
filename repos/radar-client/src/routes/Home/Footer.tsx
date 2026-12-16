import { WithChildrenProps } from '../Utility/WithChildrenProps';

export const Footer = ({ children }: WithChildrenProps) => (
  <div
    className="border-top border-gray bg-secondary bg-opacity-25"
    style={{
      padding: 15,
      borderRadius: '0 0 7px 7px',
      textAlign: 'center',
    }}
  >
    {children}
  </div>
);
