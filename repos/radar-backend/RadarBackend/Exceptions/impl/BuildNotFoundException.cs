namespace RadarBackend.Exceptions.impl
{
    public class BuildNotFoundException : NotFoundException
    {
        public BuildNotFoundException(int buildRecordId)
            : base("build record", buildRecordId) { }
    }
}
