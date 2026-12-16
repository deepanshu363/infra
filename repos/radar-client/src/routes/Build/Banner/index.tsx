import { WithHover } from '../../Utility/WithHover';
import { BranchName } from './BranchName';
import { BuildNumber } from './BuildNumber';
import { JobName } from './JobName';
import { Milestone } from './Milestone';
import { Section } from './Section';

/**
 * Displays the banner at the top of the build page
 */
export const Banner = () => (
  <div
    style={{
      display: 'flex',
      flexDirection: 'row',
      flexWrap: 'wrap',
      textAlign: 'left',
    }}
  >
    <Section
      label={
        <>
          <WithHover style={{ whiteSpace: 'normal' }}>
            <p>A build milestone is a status marking a significant state of the build cycle.</p>
            <p>
              Click on the <code>Milestones</code> tab to view the milestone change history and a
              form that allows you to update the current Milestone.
            </p>
          </WithHover>{' '}
          Milestone
        </>
      }
    >
      <Milestone />
    </Section>
    <Section label="Build">
      <BuildNumber />
    </Section>
    <Section label="Job">
      <JobName />
    </Section>
    <Section label="Branch">
      <BranchName />
    </Section>
  </div>
);
