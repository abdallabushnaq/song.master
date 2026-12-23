package de.bushnaq.abdalla.song.master;

import java.io.File;
import java.io.RandomAccessFile;
import java.util.Calendar;
import java.util.GregorianCalendar;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.mpatric.mp3agic.ID3v1;
import com.mpatric.mp3agic.ID3v1Genres;
import com.mpatric.mp3agic.ID3v1Tag;
import com.mpatric.mp3agic.ID3v2;
import com.mpatric.mp3agic.ID3v24Tag;
import com.mpatric.mp3agic.Mp3File;

import de.bushnaq.abdalla.song.master.timeline.Song;

@Component
@Scope("prototype")
public class Mp3 {
	@Value("${song.master.album.artist}")
	private String	albumArtist;
	@Value("${song.master.artist}")
	private String	artist;
	@Value("${song.master.audio.directory}")
	private String	audioDirectory;
	@Value("${song.master.composer}")
	private String	composer;

	public Mp3() {
	}

	void updateMp3(Song song) throws Exception {
		Calendar releaseDate = new GregorianCalendar();
		releaseDate.setTime(song.end);

		String	mp3FileName			= song.generateSongFileName(audioDirectory, "mp3");
		String	imageFileName		= song.generateSongFileName(audioDirectory, "png");
		String	temp1Mp3FileName	= song.generateSongFileName(audioDirectory, "temp1", "mp3");
		Mp3File	mp3File				= new Mp3File(mp3FileName);
		boolean	coverArtExists		= true;
		boolean	metadataExists		= true;

		if (!mp3File.hasId3v1Tag()) {
			song.logMessage(String.format("missing mp3 Id3v1Tag metadata detected"));
		} else {
			ID3v1	id3v1Tag	= mp3File.getId3v1Tag();
			String	year		= id3v1Tag.getYear();
			if (year == null || !year.equals("" + releaseDate.get(Calendar.YEAR))) {
				metadataExists = false;
				song.logMessage(String.format("mismatching v1tag year detected in mp3 file, expected %s found %s", "" + releaseDate.get(Calendar.YEAR), year));
			}
		}
		if (Utils.newerThan(new File(imageFileName), new File(mp3FileName))) {
			// .mp4 file is older than mp3 file
			coverArtExists = false;
		}
		if (!mp3File.hasId3v2Tag()) {
			song.logMessage(String.format("missing mp3 Id3v2Tag metadata detected"));
			coverArtExists = false;
		} else {
			ID3v2	id3v2Tag	= mp3File.getId3v2Tag();
			byte[]	albumImage	= id3v2Tag.getAlbumImage();
			if (albumImage == null || albumImage.length == 0) {
				coverArtExists = false;
			}
			String title = id3v2Tag.getTitle();
			if (title == null || !title.equals(song.name)) {
				metadataExists = false;
				song.logMessage(String.format("mismatching title detected in mp3 file, expected %s found %s", song.name, title));
			}
			String artist = id3v2Tag.getArtist();
			if (artist == null || !artist.equals(artist)) {
				metadataExists = false;
				song.logMessage(String.format("mismatching artist detected in mp3 file, expected %s found %s", artist, artist));
			}
			String albumArtist = id3v2Tag.getAlbumArtist();
			if (albumArtist == null || !albumArtist.equals(albumArtist)) {
				metadataExists = false;
				song.logMessage(String.format("mismatching album artist detected in mp3 file, expected %s found %s", albumArtist, albumArtist));
			}
			String composer = id3v2Tag.getComposer();
			if (composer == null || !composer.equals(composer)) {
				metadataExists = false;
				song.logMessage(String.format("mismatching composer detected in mp3 file, expected %s found %s", composer, composer));
			}
			String album = id3v2Tag.getAlbum();
			if (album == null || !album.equals(song.album.getName())) {
				metadataExists = false;
				song.logMessage(String.format("mismatching album detected in mp3 file, expected %s found %s", song.album.getName(), album));
			}
			String track = id3v2Tag.getTrack();
			if (track == null || !track.equals(song.track)) {
				metadataExists = false;
				song.logMessage(String.format("mismatching track detected in mp3 file, expected %s found %s", song.track, track));
			}
			int genre = id3v2Tag.getGenre();
			if (genre != ID3v1Genres.matchGenreDescription(song.genre)) {
				metadataExists = false;
				song.logMessage(String.format("mismatching genre detected in mp3 file, expected %d found %d", ID3v1Genres.matchGenreDescription(song.genre), genre));
			}
			String year = id3v2Tag.getYear();
			if (year == null || !year.equals("" + releaseDate.get(Calendar.YEAR))) {
				metadataExists = false;
				song.logMessage(String.format("mismatching v2tag year detected in mp3 file, expected %s found %s", "" + releaseDate.get(Calendar.YEAR), year));
			}
		}
		if (!mp3File.hasId3v1Tag() || !mp3File.hasId3v2Tag() || !metadataExists || !coverArtExists) {
			song.logMessage("assign metatags to mp3 file");
			// remove all tags
			{
				if (mp3File.hasCustomTag()) {
					mp3File.removeCustomTag();
				}
				if (mp3File.hasId3v1Tag()) {
					mp3File.removeId3v1Tag();
				}
				if (mp3File.hasId3v2Tag()) {
					mp3File.removeId3v2Tag();
					coverArtExists = false;
				}
			}
			// create v1 tags
			{
				ID3v1Tag id3v1Tag = new ID3v1Tag();
				mp3File.setId3v1Tag(id3v1Tag);
				id3v1Tag.setYear("" + releaseDate.get(Calendar.YEAR));
			}
			// create v2 tags
			{
				ID3v2 id3v2Tag = new ID3v24Tag();
				mp3File.setId3v2Tag(id3v2Tag);
				id3v2Tag.setTitle(song.name);
				id3v2Tag.setArtist(artist);
				id3v2Tag.setAlbumArtist(albumArtist);
				id3v2Tag.setComposer(composer);
				id3v2Tag.setAlbum(song.album.getName());
				id3v2Tag.setTrack(song.track);
				id3v2Tag.setGenre(ID3v1Genres.matchGenreDescription(song.genre));
				id3v2Tag.setYear("" + releaseDate.get(Calendar.YEAR));
			}
			{
				RandomAccessFile	file	= new RandomAccessFile(imageFileName, "r");
				byte[]				bytes	= new byte[(int) file.length()];
				file.read(bytes);
				file.close();
				ID3v2 id3v2Tag = mp3File.getId3v2Tag();
				id3v2Tag.setAlbumImage(bytes, "image/png");
			}
			{
				mp3File.save(temp1Mp3FileName);
				Utils.copyFile(temp1Mp3FileName, mp3FileName);
				new File(temp1Mp3FileName).delete();
			}
		}
	}

}
