import { WIDTH } from '../../../styles/sizes';
import { Mono } from '../../Utility/Mono';
import { ReactNode } from 'react';

type SectionProps = {
  label: ReactNode;
  children: ReactNode;
};

/**
 * Represents a section in the banner at the top of the build page
 */
export const Section = ({ label, children }: SectionProps) => (
  <div
    className="border-bottom border-gray"
    style={{
      padding: 15,
      flexGrow: 1,
      flexBasis: 0,
      minWidth: WIDTH.narrow,
      display: 'flex',
      flexDirection: 'column',
      justifyContent: 'space-between',
    }}
  >
    <div
      style={{
        whiteSpace: 'nowrap',
        display: 'flex',
        justifyContent: 'space-between',
      }}
    >
      <div style={{ marginRight: 15 }}>{label}</div>
      <div
        style={{
          whiteSpace: 'nowrap',
          overflow: 'hidden',
          textOverflow: 'ellipsis',
        }}
      >
        <Mono>{children}</Mono>
      </div>
    </div>
  </div>
);
