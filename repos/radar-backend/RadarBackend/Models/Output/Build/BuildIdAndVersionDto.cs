namespace RadarBackend.Models.Output.Build
{
    public class BuildIdAndVersionDto : Dto<int>
    {
        public int BuildRecordID { get; set; }
        public string version { get; set; }

        public override int Identity() => BuildRecordID;

        public static BuildIdAndVersionDto Create(int BuildRecordID, string version) =>
            new BuildIdAndVersionDto { BuildRecordID = BuildRecordID, version = version };
    }
}
