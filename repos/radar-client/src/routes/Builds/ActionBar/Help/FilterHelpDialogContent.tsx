import { shallowEqual } from 'react-redux';
import { ClickableFilterExample } from './ClickableFilterExample';
import { P } from './P';
import { H4 } from './H4';
import { ComparisonOperatorsHelp } from './ComparisonOperatorsHelp';
import { ReferenceTable } from './ReferenceTable';
import { useAppSelector } from '../../../../hooks/useSelector';
import { format, subMonths } from 'date-fns';

export const FilterHelpDialogContent = () => {
  const builds = useAppSelector(state => state.builds.builds, shallowEqual);
  const columns = useAppSelector(state => state.builds.columns, shallowEqual);
  const sampleJob = builds?.length && builds[0].JobName ? builds[0].JobName : 'sample-job-name';
  const sampleType = builds?.length && builds[0].Type ? builds[0].Type : 'Default';
  return (
    <div>
      <small style={{ float: 'right' }}>Click on any example to try it</small>
      <H4>Quick examples</H4>
      <ClickableFilterExample
        filters={[
          { name: 'Milestone', value: 'rc,rtqa' },
          {
            name: 'Created',
            value: '>' + format(subMonths(new Date(), 1), 'yyyy/MM/dd'),
          },
        ]}
      >
        RC and RTQA builds in the past month
      </ClickableFilterExample>
      <ClickableFilterExample
        filters={[
          { name: 'Milestone', value: 'released' },
          { name: 'Created', value: '2021/01-2021/04' },
        ]}
      >
        Builds released during Q1 2021
      </ClickableFilterExample>
      <ClickableFilterExample
        filters={[
          { name: 'Branch', value: 'master' },
          { name: 'CoverityDefects', value: '>0' },
        ]}
      >
        Builds from master branch with at least one Coverity defect
      </ClickableFilterExample>
      <ClickableFilterExample
        filters={[
          { name: 'Milestone', value: 'pass' },
          { name: 'CoverityDefects', value: '' },
        ]}
      >
        Passed builds where Coverity was not executed
      </ClickableFilterExample>
      <ClickableFilterExample
        filters={[
          { name: 'Type', value: sampleType },
          { name: 'JobName', value: `!${sampleJob}` },
        ]}
      >
        All builds of type "{sampleType}" not using job "{sampleJob}"
      </ClickableFilterExample>
      <H4>Logical operators</H4>
      <P>
        Use exclamation marks <code>!</code> to NEGATE predicates
        <ClickableFilterExample
          filters={[
            {
              name: 'Type',
              value: '!default',
            },
          ]}
        >
          To search for builds of NOT default type
        </ClickableFilterExample>
      </P>
      <P>
        Use commas <code>,</code> to OR predicates
        <ClickableFilterExample
          filters={[
            {
              name: 'Milestone',
              value: 'rc,rtqa,rtw',
            },
          ]}
        >
          To search for "RC" OR "RTQA" OR "RTW" builds
        </ClickableFilterExample>
      </P>
      <P>
        Use spaces <code>&nbsp;</code> to AND predicates
        <ClickableFilterExample
          filters={[
            {
              name: 'Milestone',
              value: 'released',
            },
            {
              name: 'Branch',
              value: 'master',
            },
          ]}
        >
          To search for "RELEASED" builds AND from "master" branch
        </ClickableFilterExample>
      </P>
      <P>
        When combining operators, they are evaluated in the following order:
        <ol>
          <li>AND</li>
          <li>OR</li>
          <li>NOT</li>
        </ol>
      </P>
      <H4>Comparison operators</H4>
      <P>
        Comparison operators available for <code>strings</code>
        <ul style={{ listStyle: 'none' }}>
          <li>
            Contains&nbsp;<code>=</code> (can be omitted)
          </li>
          <li>
            Does not contain&nbsp;<code>!</code> or <code>!=</code>
          </li>
          <li>
            No value&nbsp;<code></code>
          </li>
        </ul>
      </P>
      <P>
        Comparison operators available for <code>numbers</code> and <code>dates</code>
        <ComparisonOperatorsHelp />
      </P>
      <P>
        <em>Note:</em> for numeric fields <code>0</code> (zero) and <code></code>&nbsp;(no value)
        are not the same.
        <ClickableFilterExample
          filters={[
            {
              name: 'CoverityDefects',
              value: '',
            },
          ]}
        >
          "No value" will show builds for which coverity was not run
        </ClickableFilterExample>
        <ClickableFilterExample
          filters={[
            {
              name: 'CoverityDefects',
              value: '0',
            },
          ]}
        >
          "0" will show builds for which coverity was run, but no defects were found
        </ClickableFilterExample>
        <ClickableFilterExample
          filters={[
            {
              name: 'CoverityDefects',
              value: '>0,',
            },
          ]}
        >
          "No value or more than 0" will show builds for which coverity was either not run or
          defects were found
        </ClickableFilterExample>
      </P>
      <P>
        <em>Note:</em> ranges are inclusive for numeric fields, but exclusive for dates
        <ClickableFilterExample
          filters={[
            {
              name: 'Number',
              value: '100-200',
            },
          ]}
        >
          Search for builds from <code>100</code> to <code>200</code>, inclusive
        </ClickableFilterExample>
        <ClickableFilterExample
          filters={[
            {
              name: 'Created',
              value: '2020/01/01-2021/01-01',
            },
          ]}
        >
          Search for builds from <code>1st January 2020</code> to <code>31st December 2020</code>
        </ClickableFilterExample>
      </P>
      <H4>Full reference</H4>
      <P>Below is a list of all available columns and the operators supported for each.</P>
      <P>
        Searching by a column <code>Name</code> and <code>Short name</code> is equivalent:{' '}
        <code>{columns[0].Name}:123</code> is the same as <code>{columns[0].ShortName}:123</code>
      </P>
      <ReferenceTable />
    </div>
  );
};
