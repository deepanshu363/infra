import { FaCogs } from 'react-icons/fa';
import { MdViewAgenda, MdViewModule, MdViewWeek } from 'react-icons/md';
import { Tab } from '../Utility/Tab';
import { Tabs } from '../Utility/Tabs';

export const Menu = () => (
  <Tabs>
    <Tab icon={<MdViewAgenda />} target="/Products" />
    <Tab icon={<MdViewWeek />} target="/Components" />
    <Tab icon={<MdViewModule />} target="/Versions" />
    <Tab icon={<FaCogs />} target="/Jobs" />
  </Tabs>
);
