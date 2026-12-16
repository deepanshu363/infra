using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Build
{
    public class BuildRecordAndComponent
    {
        /// <summary>
        /// BuildRecord associated with the component
        /// </summary>
        public BuildRecord buildRecord { get; set; }

        /// <summary>
        /// Component associated with the BuildRecord
        /// </summary>
        public Component Component { get; set; }
    }
}
