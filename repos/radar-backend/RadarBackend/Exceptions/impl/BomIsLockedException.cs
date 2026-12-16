namespace RadarBackend.Exceptions.impl
{
    public class BomIsLockedException : BadRequestException
    {
        public BomIsLockedException(int buildRecordId)
            : base($"The BOM is locked for the build with id '{buildRecordId}'.") { }
    }
}
