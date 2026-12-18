package it.gov.pagopa.pu.migration.wf.service.ingestion.debtposition;

import com.opencsv.CSVReader;
import it.gov.pagopa.pu.migration.dto.generated.MigrationFileTypeEnum;
import it.gov.pagopa.pu.migration.model.Uploads;
import it.gov.pagopa.pu.migration.service.file.CsvService;
import it.gov.pagopa.pu.migration.service.file.FileArchiverService;
import it.gov.pagopa.pu.migration.service.file.FileStorerService;
import it.gov.pagopa.pu.migration.utils.faker.UploadsFaker;
import it.gov.pagopa.pu.migration.wf.dto.debtposition.DebtPositionErrorDTO;
import it.gov.pagopa.pu.migration.wf.exception.NotRetryableActivityException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebtPositionErrorsArchiverServiceTest {

  @Mock
  private FileStorerService fileStorerServiceMock;
  @Mock
  private FileArchiverService fileArchiverServiceMock;

  @Mock
  private CsvService csvServiceMock;

  private DebtPositionErrorsArchiverService service;

  public static final String FILE_NAME = "fileName";
  public static final String ERROR_CODE = "errorCode";
  public static final String ERROR_MESSAGE = "errorMessage";
  private final String errorFolder = "error";
  private final String sharedDirectory = "/tmp";
  private final MigrationFileTypeEnum fileType = MigrationFileTypeEnum.DEBT_POSITIONS;

  @BeforeEach
  void setUp() {
    service = new DebtPositionErrorsArchiverService(fileStorerServiceMock, fileArchiverServiceMock, csvServiceMock);
  }

  @Test
  void testWriteErrors_whenValidInput_thenCreatesAndArchivesCsv() throws IOException {
    List<DebtPositionErrorDTO> errorDTOList = List.of(
      new DebtPositionErrorDTO(FILE_NAME, "ipaCode1", "iud1",1L , ERROR_CODE, ERROR_MESSAGE),
      new DebtPositionErrorDTO(FILE_NAME, "ipaCode2","iud2", 1L, ERROR_CODE, ERROR_MESSAGE)
    );
    Path workingDirectory = Path.of("build", "test");
    Uploads upload = UploadsFaker.buildUploads(fileType);
    Path expectedErrorFilePath = workingDirectory.resolve("ERROR-fileName.csv");

    // When
    service.writeErrors(workingDirectory, upload, errorDTOList, "fileName.cdv");

    // Then
    verify(csvServiceMock)
      .createCsv(eq(expectedErrorFilePath), any(), any());
  }

  @Test
  void testWriteErrors_whenErrorListEmpty_thenReturn() throws IOException {
    Path workingDirectory = Path.of("build", "test");
    Uploads upload = UploadsFaker.buildUploads(fileType);
    Path expectedErrorFilePath = workingDirectory.resolve("ERROR-fileName.csv");

    // When
    service.writeErrors(workingDirectory, upload, List.of(), "fileName.csv");

    // Then
    verify(csvServiceMock, times(0))
      .createCsv(eq(expectedErrorFilePath), any(), any());
  }

  @Test
  void testWriteErrors_whenIOException_thenThrowsActivitiesException() throws IOException {
    List<DebtPositionErrorDTO> errorDTOList = List.of(
      new DebtPositionErrorDTO(FILE_NAME, "ipaCode1", "iud",1L , ERROR_CODE, ERROR_MESSAGE)
    );
    Path workingDirectory = Path.of("build", "test");
    Uploads upload = UploadsFaker.buildUploads(fileType);
    Path expectedErrorFilePath = workingDirectory.resolve("ERROR-fileName.csv");

    doThrow(new IOException("Error creating CSV"))
      .when(csvServiceMock)
      .createCsv(eq(expectedErrorFilePath), any(), any());

    // When & Then
    NotRetryableActivityException exception = assertThrows(NotRetryableActivityException.class, () ->
      service.writeErrors(workingDirectory, upload, errorDTOList, "fileName.csv"));
    assertEquals("Error creating CSV", exception.getMessage());
  }

  @Test
  void writesAlignedCsvAndEmptyUnknownValues(@TempDir Path directory) throws Exception {
    DebtPositionErrorsArchiverService realService = new DebtPositionErrorsArchiverService(
      fileStorerServiceMock, fileArchiverServiceMock, new CsvService(',', '"'));
    List<DebtPositionErrorDTO> errors = List.of(
      new DebtPositionErrorDTO("source.csv", "ipa", "iud", 7L, "ERROR", "message, quoted"),
      new DebtPositionErrorDTO(null, null, null, 8L, null, null));

    realService.writeErrors(directory, new Uploads(), errors, "ipa-source.csv");

    try (CSVReader reader = new CSVReader(Files.newBufferedReader(directory.resolve("ERROR-ipa-source.csv")))) {
      List<String[]> rows = reader.readAll();
      assertEquals(3, rows.size());
      assertArrayEquals(new String[]{"File Name", "Ipa Code", "IUD", "Row Number", "Error Code", "Error Message"}, rows.get(0));
      assertArrayEquals(new String[]{"ipa-source.csv", "ipa", "iud", "7", "ERROR", "message, quoted"}, rows.get(1));
      assertArrayEquals(new String[]{"ipa-source.csv", "ipa", "", "8", "", ""}, rows.get(2));
    }
  }

  @Test
  void writesEmptyIpaWhenFileNameHasNoIpaPrefix(@TempDir Path directory) throws Exception {
    DebtPositionErrorsArchiverService realService = new DebtPositionErrorsArchiverService(
      fileStorerServiceMock, fileArchiverServiceMock, new CsvService(',', '"'));
    DebtPositionErrorDTO error = new DebtPositionErrorDTO(null, null, null, 1L, "ERROR", "message");

    realService.writeErrors(directory, new Uploads(), List.of(error), "source.csv");

    try (CSVReader reader = new CSVReader(Files.newBufferedReader(directory.resolve("ERROR-source.csv")))) {
      reader.readNext();
      assertArrayEquals(new String[]{"source.csv", "", "", "1", "ERROR", "message"}, reader.readNext());
    }
  }

  @Test
  void givenNoErrorsWhenArchiveErrorFilesThenReturnNull() {
    // Given
    Path workingDirectory = Path.of("build");

    // When
    String result = service.archiveErrorFiles(workingDirectory, new Uploads());

    // Then
    Assertions.assertNull(result);
  }

  @Test
  void givenErrorsWhenArchiveErrorFilesThenCompressAndArchiveThem() throws IOException {
    // Given
    Path workingDirectory = Path.of("build", "test");
    Files.createDirectories(workingDirectory);
    Path errorFile = Files.createTempFile(workingDirectory, "ERROR-", ".csv");
    try {
      Uploads upload = UploadsFaker.buildUploads(fileType);
      String expectedZipErrorFileName = "ERROR-fileName.zip";

      when(fileStorerServiceMock.buildErrorFolderPath(upload))
        .thenReturn(Path.of(sharedDirectory, upload.getOrganizationId() + "", upload.getFilePathName(), errorFolder));

      // When
      String result = service.archiveErrorFiles(workingDirectory, upload);

      // Then
      Assertions.assertEquals(expectedZipErrorFileName, result);

      verify(fileArchiverServiceMock)
        .compressAndArchive(List.of(errorFile), Path.of("build/test/" + expectedZipErrorFileName), Path.of(sharedDirectory, upload.getOrganizationId() + "", upload.getFilePathName(), errorFolder));
    } finally {
      Files.delete(errorFile);
    }
  }

  @Test
  void givenArchiveErrorFilesWhenIOExceptionThenReturnNull() throws IOException {
    // Given
    Path workingDirectory = Path.of("build", "test");
    Files.createDirectories(workingDirectory);
    Path errorFile = Files.createTempFile(workingDirectory, "ERROR-", ".csv");
    try {
      Uploads upload = UploadsFaker.buildUploads(fileType);
      String expectedZipErrorFileName = "ERROR-fileName.zip";

      when(fileStorerServiceMock.buildErrorFolderPath(upload))
        .thenReturn(Path.of(sharedDirectory, upload.getOrganizationId() + "", upload.getFilePathName(), errorFolder));

      doThrow(new IOException("Error")).when(fileArchiverServiceMock)
        .compressAndArchive(List.of(errorFile), Path.of("build/test/" + expectedZipErrorFileName), Path.of(sharedDirectory, upload.getOrganizationId() + "", upload.getFilePathName(), errorFolder));

      // When
      String result = service.archiveErrorFiles(workingDirectory, upload);

      // Then
      Assertions.assertNull(result);

    } finally {
      Files.delete(errorFile);
    }
  }

}
