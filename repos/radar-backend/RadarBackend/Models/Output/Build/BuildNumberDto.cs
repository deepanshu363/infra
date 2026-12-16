namespace RadarBackend.Models.Output.Build
{
    public class BuildNumberDto<T>
    {
        public string BuildNumber { get; set; }
        public T BuildRecordID { get; set; }
        public string PackageNumber { get; set; }
    }
}
