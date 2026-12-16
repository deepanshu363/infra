import { BuildStep } from '../../../redux/slices/build/types';
import { DumbTable } from '../../Common/DumbTable/DumbTable';
import { LocalTime } from '../../Utility/LocalTime';
import { Section } from '../Common/Section';
import { valueClassName } from '../../../styles/build';
import { useAppSelector } from '../../../hooks/useSelector';

export const Stages = () => {
  const error = useAppSelector(state => Boolean(state.build.record.error));
  if (error) {
    return null;
  }
  return (
    <Section title="Stages">
      <DumbTable<BuildStep>
        item="stages"
        data={state => state.build.record.data.BuildSteps}
        fetching={state => state.build.record.fetching}
        error={() => ''}
        marginBottom={0}
        columns={[
          { name: 'Time', selector: row => <LocalTime utc={row.TimeStamp} /> },
          { name: 'Name', selector: row => row.StepName || '\u2013' },
          {
            name: 'Result',
            selector: row => (
              <span className={valueClassName(row.StepResult)}>{row.StepResult || '\u2013'}</span>
            ),
          },
        ]}
      />
    </Section>
  );
};
